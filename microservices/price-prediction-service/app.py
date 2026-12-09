from pathlib import Path
from fastapi import FastAPI
from pydantic import BaseModel, Field
import joblib
import pandas as pd
app = FastAPI(title="Crop Price Prediction — Demo")
model = joblib.load(Path(__file__).with_name("model.joblib"))
class PredictionRequest(BaseModel):
    month: int = Field(ge=1, le=12)
    rainfall: float = Field(ge=0, le=1000)
    demand: float = Field(ge=0, le=1000)
    temperature: float = Field(ge=-20, le=60)
@app.get("/health")
def health(): return {"status":"ok"}
@app.post("/predict")
def predict(request: PredictionRequest):
    row = pd.DataFrame([request.model_dump()])[["month","rainfall","demand","temperature"]]
    estimate = float(model.predict(row.to_numpy())[0])
    return {"predictedPrice":round(estimate,2),"unit":"INR/quintal","demoOnly":True}
