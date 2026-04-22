# Warehouse Management System (WMS) Specification Document

## System Overview

We are building an enterprise-grade, microservices-ready Warehouse Management System specifically tailored for 3PL (Third-Party Logistics) providers. The system natively orchestrates multi-tenant receiving, algorithm-driven inventory management, wave picking, shipping, and complex activity-based commercial billing.

## Technology Stack

- **Backend**: Java 17 / Spring Boot 4.x (core transactional APIs)
- **AI/ML Microservice**: Python FastAPI for TSP pick-path routing, XGBoost/Prophet demand forecasting
- **Database**: PostgreSQL (strictly normalized 3NF), Spring Data JPA
- **Frontend (Web Dashboard)**: Thymeleaf + vanilla JS with dark-theme responsive UI
- **Authentication**: JWT (stateless, RS256-compatible) with RBAC (ADMIN/MANAGER/WORKER)
- **Interoperability**: RESTful APIs, webhook support, VDA 5050 JSON payload structures for AMR

## Core Data Entities

- **ClientEntity**: Multi-tenant ID tracking, billing tariff configuration
- **Warehouse, Location (Zone/Rack/Shelf/Bin)**: Hierarchical physical location tracking
- **Product**: Item master with SKU, barcode, dimensions, velocity/weight classification
- **Inventory (Ledger)**: Central transactional source of truth (stock per bin/SKU/lot)
- **LotBatch**: Batch/lot tracking with expiry (FEFO/FIFO enforcement)
- **SalesOrder / SalesOrderLine**: Outbound orders linked to clients
- **PickingTask**: Interleaved workforce assignments with wave/batch grouping
- **MovementHistory**: Immutable audit trail for all inventory transactions
- **BillingRecord**: Activity-based 3PL billing (storage, receiving, pick/pack, accessorial)
- **ReturnOrder**: Reverse logistics – RMA, inspection, restocking
- **CrossDockTask**: Receive-to-ship bypass workflow

## 3PL Multi-Tenancy Requirements

- Every Product, Order, and Inventory record MUST reference a ClientEntity
- Strict data segregation: queries scoped by client_id
- Client portals: self-service dashboards filtered by client
- Automated billing: every operational event translated to billable metric

## AI Integration

- **Pick-Path Optimization**: TSP via Manhattan distance on warehouse grid coordinates
- **Demand Forecasting**: Time-series models (Prophet, XGBoost, LSTM) on Kaggle logistics datasets
- **Agentic Workflows**: Dynamic slotting agent, exception-handling agent
- **NLP Intent Parsing**: GPT-4o-mini with rule-based fallback
- **Voice Interface**: STT/TTS for hands-free warehouse operations
