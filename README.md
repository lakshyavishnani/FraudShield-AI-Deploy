# FraudShield AI — Java Spring Boot + XGBoost

This version replaces the original Python/FastAPI backend with a Java 17 + Spring Boot REST API and XGBoost4J. The React + Vite frontend is retained and continues to call the backend on port `8000`.

## Architecture

- **Frontend:** React + Vite + Chart.js (unchanged)
- **Backend:** Java 17 + Spring Boot REST API
- **Machine learning:** XGBoost4J (Java API)
- **Dataset:** PaySim CSV (`AIML Dataset.csv`)
- **Model format:** XGBoost JSON model (`models/fraudshield-model.json`)
- **Metrics:** `models/metrics.json`

The Java training program and Java prediction service share the same 15 feature definitions. The previous Python `model.pkl` is not compatible with XGBoost4J and is not used by this version; train a new model using the Java training program.

## Project structure

```text
FraudShieldAI/
├── AIML Dataset.csv                 # Add PaySim data here (not included)
├── backend/
│   ├── pom.xml                      # Maven dependencies
│   ├── src/main/java/com/fraudshield/
│   │   ├── FraudShieldApplication.java
│   │   ├── config/CorsConfig.java
│   │   ├── controller/FraudController.java
│   │   ├── dto/TransactionRequest.java
│   │   ├── dto/PredictionResponse.java
│   │   ├── service/FeatureEngineeringService.java
│   │   ├── service/ModelService.java
│   │   └── training/TrainModel.java
│   └── src/main/resources/application.properties
├── frontend/                        # React + Vite dashboard
└── models/                           # Generated model + metrics (created at training)
```

## Requirements

- Java 17 or later
- Maven 3.8 or later
- Node.js 20 or later and npm
- PaySim CSV with columns: `step`, `type`, `amount`, `oldbalanceOrg`, `newbalanceOrig`, `oldbalanceDest`, `newbalanceDest`, `isFraud`

## Run on macOS

### 1. Add the dataset

Put the PaySim dataset in the project root (the same level as `backend` and `frontend`) and name it exactly `AIML Dataset.csv`. The dataset is not included in this ZIP.

### 2. Train XGBoost using Java

Open a terminal in the project root:

```bash
cd backend
mvn -DskipTests compile exec:java -Dexec.mainClass=com.fraudshield.training.TrainModel -Dexec.args="../AIML Dataset.csv"
```

The trainer selects a deterministic random sample of up to 200,000 rows, performs a stratified 80/20 train/test split, applies `scale_pos_weight`, trains 300 XGBoost boosting rounds, evaluates the held-out set and saves:

- `backend/models/fraudshield-model.json`
- `backend/models/metrics.json`
- `backend/models/feature_names.json`

### 3. Start the Java backend

From the `backend` folder:

```bash
mvn spring-boot:run
```

- API status: http://localhost:8000/
- Swagger UI: http://localhost:8000/swagger-ui/index.html
- Prediction: `POST http://localhost:8000/predict`
- Metrics: `GET http://localhost:8000/metrics`

### 4. Start the React frontend

Open a second terminal in the project root:

```bash
cd frontend
npm install
npm run dev
```

Open the Vite URL, normally http://localhost:5173. The frontend already points to `http://localhost:8000`, so no frontend API URL change is needed.

## API example

`POST /predict`

```json
{
  "step": 1,
  "type": "TRANSFER",
  "amount": 181,
  "oldbalanceOrg": 181,
  "newbalanceOrig": 0,
  "oldbalanceDest": 0,
  "newbalanceDest": 0
}
```

Example response shape:

```json
{
  "is_fraud": false,
  "probability": 0.12,
  "risk_level": "LOW",
  "features_used": {
    "step": 1,
    "type_enc": 1,
    "amount": 181,
    "log_amount": 5.204,
    "oldbalanceOrg": 181,
    "newbalanceOrig": 0,
    "oldbalanceDest": 0,
    "newbalanceDest": 0,
    "orig_diff": 181,
    "dest_diff": 0,
    "orig_balance_ratio": 0,
    "dest_balance_ratio": 0,
    "amount_orig_ratio": 0.9945,
    "surp_orig": 0,
    "surp_dest": 181
  }
}
```

The values above illustrate the response format only; actual probability depends on the trained model.

## Model logic retained from the report

The Java implementation retains the report's 15 engineered features, transaction type encoding, XGBoost classifier, 300 boosting rounds, max depth 6, learning rate 0.1, row/column subsampling 0.8, fraud-class weighting, 0.50 fraud decision threshold and risk bands:

| Probability | Risk level | Verdict |
|---|---|---|
| below 0.20 | LOW | Not fraud |
| 0.20 to below 0.50 | MEDIUM | Not fraud |
| 0.50 to below 0.80 | HIGH | Fraud |
| 0.80 and above | CRITICAL | Fraud |

## Important notes

- This is an academic demonstration using simulated PaySim data, not a connection to a live bank.
- The Python pickle model from the previous version cannot be loaded by Java. The model must be retrained and saved in XGBoost's JSON format.
- The report's published performance numbers are not hard-coded; `metrics.json` contains the measurements from your own training run.
- This version does not add authentication, transaction history storage, or payment blocking.
- XGBoost4J uses native libraries. If Maven reports a platform/native-library error on your machine, check that your Java architecture and the XGBoost4J native artifact are compatible.
