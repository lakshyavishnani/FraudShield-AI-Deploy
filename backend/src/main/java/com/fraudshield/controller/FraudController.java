package com.fraudshield.controller;

import com.fraudshield.dto.PredictionResponse;
import com.fraudshield.dto.TransactionRequest;
import com.fraudshield.service.ModelService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;

@RestController
public class FraudController {
    private final ModelService model;
    public FraudController(ModelService model){this.model=model;}
    @GetMapping("/") public Map<String,Object> home(){return Map.of("message","FraudShield AI Java API is running","model_loaded",model.isLoaded(),"docs","/swagger-ui/index.html");}
    @PostMapping("/predict") public PredictionResponse predict(@Valid @RequestBody TransactionRequest request){
        try{return model.predict(request);}catch(IllegalStateException e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,e.getMessage());}catch(Exception e){throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,e.getMessage());}
    }
    @GetMapping("/metrics") public Map<String,Object> metrics(){
        try{return model.metrics();}catch(Exception e){throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,e.getMessage());}
    }
}
