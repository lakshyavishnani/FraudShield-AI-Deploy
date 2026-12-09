package com.fraudshield.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudshield.dto.PredictionResponse;
import com.fraudshield.dto.TransactionRequest;
import jakarta.annotation.PostConstruct;
import ml.dmlc.xgboost4j.java.Booster;
import ml.dmlc.xgboost4j.java.DMatrix;
import ml.dmlc.xgboost4j.java.XGBoost;
import org.springframework.stereotype.Service;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@Service
public class ModelService {
    private final FeatureEngineeringService features;
    private final ObjectMapper mapper;
    private Booster booster;
    private final Path modelPath=Path.of("models","fraudshield-model.json");
    private final Path metricsPath=Path.of("models","metrics.json");
    public ModelService(FeatureEngineeringService features,ObjectMapper mapper){this.features=features;this.mapper=mapper;}
    @PostConstruct public void loadModel(){
        try { if(Files.exists(modelPath)) booster=XGBoost.loadModel(modelPath.toString()); }
        catch(Exception e){throw new IllegalStateException("Could not load XGBoost model: "+e.getMessage(),e);}
    }
    public boolean isLoaded(){return booster!=null;}
    public PredictionResponse predict(TransactionRequest request) throws Exception {
        if(booster==null) throw new IllegalStateException("Model not found. Run the Java training command first: mvn spring-boot:run -Dspring-boot.run.arguments=--train");
        double[] values=features.values(request); float[] row=new float[values.length];
        for(int i=0;i<values.length;i++) row[i]=(float)values[i];
        DMatrix matrix=new DMatrix(row,1,row.length,Float.NaN);
        float[][] prediction=booster.predict(matrix); matrix.dispose();
        double probability=prediction[0][0]; boolean fraud=probability>=0.5;
        String risk=probability<0.20?"LOW":probability<0.50?"MEDIUM":probability<0.80?"HIGH":"CRITICAL";
        return new PredictionResponse(fraud,Math.round(probability*1_000_000d)/1_000_000d,risk,features.asMap(values));
    }
    public Map<String,Object> metrics() throws Exception {
        if(!Files.exists(metricsPath)) throw new IllegalStateException("Metrics not found. Train the model first.");
        return mapper.readValue(metricsPath.toFile(),new TypeReference<>(){});
    }
}
