from pathlib import Path
import joblib
import numpy as np
from sklearn.ensemble import RandomForestRegressor
# Synthetic data for teaching ONLY. Not actual agricultural market observations.
rng = np.random.default_rng(42)
X = np.column_stack([rng.integers(1, 13, 600), rng.uniform(0, 350, 600),
                     rng.uniform(10, 100, 600), rng.uniform(12, 42, 600)])
y = 1500 + X[:, 2] * 12 - X[:, 1] * 0.9 + (X[:, 3] - 24) * 8 + rng.normal(0, 80, 600)
model = RandomForestRegressor(n_estimators=80, random_state=42)
model.fit(X,y)
joblib.dump(model, Path(__file__).with_name("model.joblib"))
print("Saved synthetic educational model")
