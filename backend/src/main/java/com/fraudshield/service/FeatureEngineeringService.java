package com.fraudshield.service;

import com.fraudshield.dto.TransactionRequest;
import org.springframework.stereotype.Service;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class FeatureEngineeringService {
    public static final String[] FEATURE_NAMES = {"step","type_enc","amount","log_amount","oldbalanceOrg","newbalanceOrig","oldbalanceDest","newbalanceDest","orig_diff","dest_diff","orig_balance_ratio","dest_balance_ratio","amount_orig_ratio","surp_orig","surp_dest"};
    private static final Map<String, Float> TYPE_MAP = Map.of("PAYMENT",0f,"TRANSFER",1f,"CASH_OUT",2f,"DEBIT",3f,"CASH_IN",4f);

    public double[] values(TransactionRequest r) {
        double amount=r.getAmount(), oldOrg=r.getOldbalanceOrg(), newOrg=r.getNewbalanceOrig();
        double oldDest=r.getOldbalanceDest(), newDest=r.getNewbalanceDest();
        double origDiff=oldOrg-newOrg, destDiff=newDest-oldDest;
        double[] v={r.getStep(), TYPE_MAP.getOrDefault(r.getType().toUpperCase(),-1f), amount,
                Math.log1p(amount), oldOrg, newOrg, oldDest, newDest, origDiff, destDiff,
                oldOrg>0?newOrg/(oldOrg+1):0, oldDest>0?newDest/(oldDest+1):0,
                oldOrg>0?amount/(oldOrg+1):0, Math.abs(origDiff-amount), Math.abs(destDiff-amount)};
        return v;
    }
    public Map<String,Double> asMap(double[] values) {
        Map<String,Double> result=new LinkedHashMap<>();
        for(int i=0;i<FEATURE_NAMES.length;i++) result.put(FEATURE_NAMES[i],values[i]);
        return result;
    }
}
