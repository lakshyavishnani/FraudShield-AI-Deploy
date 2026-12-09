package com.fraudshield.dto;
import java.util.Map;
public record PredictionResponse(boolean is_fraud, double probability, String risk_level, Map<String, Double> features_used) {}
