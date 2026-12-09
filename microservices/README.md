# Farmer Consumer Marketplace — Microservices

This folder contains the new independent services implementation. The original `farmerConsumer/` project is preserved.

## Features

- API gateway (8080) and JWT authentication
- Crop listing service
- Order service with Kafka order-events producer
- Notification consumer
- Python FastAPI + scikit-learn synthetic crop-price demo

## Next steps

The full source distribution is also available as a downloadable ZIP from the ChatGPT conversation. Extract it and copy the source into this folder; run `docker compose up --build` from the extracted root. This repository branch currently contains the integration overview only.

**Note:** Price data is synthetic for demonstration, not actual mandi prices.
