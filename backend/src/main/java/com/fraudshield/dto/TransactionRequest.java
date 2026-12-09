package com.fraudshield.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public class TransactionRequest {
    private int step = 1;
    @NotBlank private String type = "TRANSFER";
    @PositiveOrZero private double amount = 1000;
    @PositiveOrZero private double oldbalanceOrg = 1000;
    @PositiveOrZero private double newbalanceOrig = 0;
    @PositiveOrZero private double oldbalanceDest = 0;
    @PositiveOrZero private double newbalanceDest = 0;
    public int getStep(){return step;} public void setStep(int v){step=v;}
    public String getType(){return type;} public void setType(String v){type=v;}
    public double getAmount(){return amount;} public void setAmount(double v){amount=v;}
    public double getOldbalanceOrg(){return oldbalanceOrg;} public void setOldbalanceOrg(double v){oldbalanceOrg=v;}
    public double getNewbalanceOrig(){return newbalanceOrig;} public void setNewbalanceOrig(double v){newbalanceOrig=v;}
    public double getOldbalanceDest(){return oldbalanceDest;} public void setOldbalanceDest(double v){oldbalanceDest=v;}
    public double getNewbalanceDest(){return newbalanceDest;} public void setNewbalanceDest(double v){newbalanceDest=v;}
}
