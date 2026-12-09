package com.fraudshield.training;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudshield.service.FeatureEngineeringService;
import ml.dmlc.xgboost4j.java.Booster;
import ml.dmlc.xgboost4j.java.DMatrix;
import ml.dmlc.xgboost4j.java.XGBoost;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Run with: mvn -q -DskipTests package; java -cp ... TrainModel AIML Dataset.csv */
public class TrainModel {
    private static final int SAMPLE_LIMIT=200_000;
    private static final String[] NAMES=FeatureEngineeringService.FEATURE_NAMES;
    private record Row(float[] x,float y) {}
    public static void main(String[] args) throws Exception {
        Path csv=Path.of(args.length>0?args[0]:"../AIML Dataset.csv");
        if(!Files.exists(csv)) throw new IllegalArgumentException("Dataset not found: "+csv.toAbsolutePath());
        System.out.println("Reading PaySim data and selecting up to "+SAMPLE_LIMIT+" rows...");
        List<Row> sample=reservoirSample(csv,SAMPLE_LIMIT,42L);
        List<Row> genuine=new ArrayList<>(), fraud=new ArrayList<>();
        for(Row row:sample){if(row.y()>0.5f)fraud.add(row);else genuine.add(row);}
        if(fraud.size()<2) throw new IllegalStateException("Dataset must contain at least two fraud rows.");
        Random random=new Random(42); Collections.shuffle(genuine,random); Collections.shuffle(fraud,random);
        List<Row> train=new ArrayList<>(), test=new ArrayList<>();
        splitClass(genuine,train,test); splitClass(fraud,train,test);
        Collections.shuffle(train,random); Collections.shuffle(test,random);
        float[] trainX=flatten(train), trainY=labels(train), testX=flatten(test), testY=labels(test);
        DMatrix trainMat=new DMatrix(trainX,train.size(),NAMES.length,Float.NaN); trainMat.setLabel(trainY);
        DMatrix testMat=new DMatrix(testX,test.size(),NAMES.length,Float.NaN); testMat.setLabel(testY);
        float positives=0;for(float y:trainY)if(y==1)positives++;
        Map<String,Object> params=new HashMap<>();
        params.put("booster","gbtree");params.put("objective","binary:logistic");params.put("eval_metric","aucpr");
        params.put("max_depth",6);params.put("eta",0.1);params.put("subsample",0.8);params.put("colsample_bytree",0.8);
        params.put("scale_pos_weight",(trainY.length-positives)/positives);params.put("seed",42);params.put("nthread",Math.max(1,Runtime.getRuntime().availableProcessors()-1));
        Map<String,DMatrix> watches=new LinkedHashMap<>();watches.put("train",trainMat);watches.put("test",testMat);
        System.out.println("Training XGBoost model (300 boosting rounds)...");
        Booster booster=XGBoost.train(trainMat,params,300,watches,null,null);
        float[][] raw=booster.predict(testMat); double[] scores=new double[raw.length];for(int i=0;i<raw.length;i++)scores[i]=raw[i][0];
        Map<String,Object> metrics=calculateMetrics(testY,scores,booster);
        Path out=Path.of("models");Files.createDirectories(out);booster.saveModel(out.resolve("fraudshield-model.json").toString());
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(out.resolve("metrics.json").toFile(),metrics);
        new ObjectMapper().writerWithDefaultPrettyPrinter().writeValue(out.resolve("feature_names.json").toFile(),NAMES);
        trainMat.dispose();testMat.dispose();booster.dispose();
        System.out.println("Training complete. Model and metrics saved in "+out.toAbsolutePath());
        System.out.println("Accuracy="+metrics.get("accuracy")+", F1="+metrics.get("f1_score")+", Average precision="+metrics.get("avg_precision"));
    }
    private static List<Row> reservoirSample(Path csv,int limit,long seed)throws Exception{
        Random r=new Random(seed);List<Row> reservoir=new ArrayList<>(limit);long seen=0;
        try(Reader reader=Files.newBufferedReader(csv);CSVParser parser=CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).setTrim(true).build().parse(reader)){
            for(CSVRecord rec:parser){
                String type=rec.get("type").toUpperCase(Locale.ROOT);float typeEnc=switch(type){case "PAYMENT"->0;case "TRANSFER"->1;case "CASH_OUT"->2;case "DEBIT"->3;case "CASH_IN"->4;default->-1;};
                double amount=d(rec,"amount"), oldOrg=d(rec,"oldbalanceOrg"), newOrg=d(rec,"newbalanceOrig"), oldDest=d(rec,"oldbalanceDest"), newDest=d(rec,"newbalanceDest");
                double orig=oldOrg-newOrg,dest=newDest-oldDest;
                float[] x={(float)d(rec,"step"),typeEnc,(float)amount,(float)Math.log1p(amount),(float)oldOrg,(float)newOrg,(float)oldDest,(float)newDest,(float)orig,(float)dest,
                    (float)(oldOrg>0?newOrg/(oldOrg+1):0),(float)(oldDest>0?newDest/(oldDest+1):0),(float)(oldOrg>0?amount/(oldOrg+1):0),(float)Math.abs(orig-amount),(float)Math.abs(dest-amount)};
                Row row=new Row(x,(float)d(rec,"isFraud"));seen++;
                if(reservoir.size()<limit)reservoir.add(row);else{long j=(long)(r.nextDouble()*seen);if(j<limit)reservoir.set((int)j,row);}
            }
        }
        return reservoir;
    }
    private static double d(CSVRecord r,String key){return Double.parseDouble(r.get(key));}
    private static void splitClass(List<Row> rows,List<Row> train,List<Row> test){int nTest=Math.max(1,(int)Math.round(rows.size()*0.2));test.addAll(rows.subList(0,nTest));train.addAll(rows.subList(nTest,rows.size()));}
    private static float[] flatten(List<Row> rows){float[] a=new float[rows.size()*NAMES.length];int p=0;for(Row row:rows)for(float v:row.x())a[p++]=v;return a;}
    private static float[] labels(List<Row> rows){float[] a=new float[rows.size()];for(int i=0;i<a.length;i++)a[i]=rows.get(i).y();return a;}
    private static Map<String,Object> calculateMetrics(float[] y,double[] score,Booster booster)throws Exception{
        int tn=0,fp=0,fn=0,tp=0;double sum=0;List<Integer> order=new ArrayList<>();
        for(int i=0;i<y.length;i++){boolean pred=score[i]>=0.5,actual=y[i]>=0.5;if(actual&&pred)tp++;else if(actual)fn++;else if(pred)fp++;else tn++;sum+=Math.pow(score[i]-y[i],2);order.add(i);}
        order.sort((a,b)->Double.compare(score[b],score[a]));double positives=tp+fn,ap=0;int found=0;
        for(int rank=0;rank<order.size();rank++){if(y[order.get(rank)]>=0.5){found++;ap+=(double)found/(rank+1);}}ap=positives==0?0:ap/positives;
        double precision=tp+fp==0?0:(double)tp/(tp+fp),recall=tp+fn==0?0:(double)tp/(tp+fn),f1=precision+recall==0?0:2*precision*recall/(precision+recall);
        // ROC-AUC by pairwise ranking (ties receive half credit).
        double auc=rocAuc(y,score);
        Map<String,Object> m=new LinkedHashMap<>();m.put("accuracy",(double)(tp+tn)/y.length);m.put("precision",precision);m.put("recall",recall);m.put("f1_score",f1);m.put("roc_auc",auc);m.put("avg_precision",ap);m.put("fraud_rate",positives/y.length);m.put("confusion_matrix",List.of(List.of(tn,fp),List.of(fn,tp)));
        Map<String,Double> imp=booster.getScore(NAMES,"gain");List<Map<String,Object>> fi=new ArrayList<>();for(String name:NAMES){Map<String,Object> item=new LinkedHashMap<>();item.put("feature",name);item.put("importance",imp.getOrDefault(name,0.0));fi.add(item);}fi.sort((a,b)->Double.compare((double)b.get("importance"),(double)a.get("importance")));m.put("feature_importances",fi);return m;
    }
    private static double rocAuc(float[] y,double[] s){List<Integer> pos=new ArrayList<>(),neg=new ArrayList<>();for(int i=0;i<y.length;i++)(y[i]>=0.5?pos:neg).add(i);if(pos.isEmpty()||neg.isEmpty())return 0;double wins=0;for(int p:pos)for(int n:neg){if(s[p]>s[n])wins++;else if(s[p]==s[n])wins+=0.5;}return wins/(pos.size()*neg.size());}
}
