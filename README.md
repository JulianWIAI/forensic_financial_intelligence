# Predictive Variance Analysis — Forensic Financial Intelligence

## Overview

This project is an enterprise-grade Predictive Variance Analysis application designed to bridge the gap between traditional management accounting (Controlling) and modern artificial intelligence.

Traditional controlling relies heavily on backward-looking Soll-Ist-Abgleiche (planned vs. actual comparisons). This tool transforms that process into a proactive, investigative system. By applying advanced mathematical forensics — specifically **Benford's Law** — it acts as a steganography detector for corporate ledgers, stripping away the camouflage of fabricated numbers to reveal potential financial manipulation or fraud.

The system is built on a robust, cross-platform microservice architecture, utilizing a Java Spring Boot backend for secure business logic and a Python FastAPI microservice for advanced statistical analysis.

---

## Core Features

**Forensic Anomaly Engine (AI Microservice)**
A Python-based engine that analyzes transaction datasets against the logarithmic distribution expected by Benford's Law. It calculates the Mean Absolute Error (MAE) to identify datasets that deviate from natural financial behavior.

**Executive Dashboard (UI)**
A lightweight, responsive dashboard built with Vanilla JavaScript and Chart.js. It visualizes the expected mathematical curve against actual ledger data, turning raw statistical deviations into an immediate, actionable insight for controllers.

**Automated Alerting Pipeline**
The Java backend is wired with scheduled jobs to proactively scan cost centers. If the Python engine flags an anomaly surpassing the safety threshold (MAE > 3 %), the system simulates an urgent notification protocol for financial officers.

**Resilient Architecture**
Implements deterministic mock fallbacks (503 catch) to ensure the UI remains functional and demonstrative even if the AI service goes offline.

---

## Architecture

This project demonstrates a clear separation of concerns, utilizing the right tool for the right job.

### Backend — Java / Spring Boot
- Handles data routing, scheduled tasks, and REST API exposure (`GET /api/audit/{id}`)
- Generates both mathematically sound (log-uniform) and manipulated (flat uniform) synthetic transaction datasets for demonstration
- Acts as the secure gateway to the AI microservice

### AI Engine — Python / FastAPI
- Exposes a high-performance endpoint (`POST /detect-anomalies`)
- Utilizes pandas and NumPy for rapid statistical processing and calculation of Benford's Law deviation

### Frontend — HTML / JS / CSS
- Served statically from the Spring Boot backend
- Renders complex mixed-chart visualizations dynamically based on API responses

---

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.2.5, Spring Web, Spring Data JPA, H2 |
| AI Engine | Python 3.x, FastAPI, Uvicorn, pandas, NumPy, Pydantic |
| Frontend | HTML5, CSS3, Vanilla JavaScript, Chart.js |

---

## Getting Started

The project is designed to be fully cross-platform (Windows / macOS / Linux) and runnable via a single entry-point script.

### Prerequisites

- Java Development Kit (JDK) 17 or higher
- Python 3.8 or higher

### Installation & Execution

1. Clone the repository:

```bash
git clone https://github.com/JulianWIAI/forensic-financial-intelligence.git
cd forensic-financial-intelligence
```

2. Set up the Python virtual environment (first run only):

```bash
# Windows
python -m venv ai_service/.venv
ai_service/.venv/Scripts/pip install -r ai_service/requirements.txt

# macOS / Linux
python3 -m venv ai_service/.venv
ai_service/.venv/bin/pip install -r ai_service/requirements.txt
```

3. Start both services via the launcher:

```bash
# Windows
python app_launcher.py

# macOS / Linux
python3 app_launcher.py
```

The launcher automatically detects the host OS, starts the Python FastAPI service on port **8000**, and launches the Spring Boot backend on port **8080**.

4. Open your browser and navigate to **http://localhost:8080/**

### Starting services individually

**Java backend only:**
```bash
cd backend
./mvnw spring-boot:run        # macOS / Linux
mvnw.cmd spring-boot:run      # Windows
```

**Python AI service only:**
```bash
cd ai_service
../.venv/Scripts/python -m uvicorn main:app --reload   # Windows
../.venv/bin/python  -m uvicorn main:app --reload      # macOS / Linux
```

---

## Demonstration Guide

To see the anomaly detection in action:

**Test a clean ledger** — Enter `CC-IT-042` (or any ID ending in an even digit). The system generates a Benford-conformant dataset. You will see a green status banner and data bars aligning closely with the expected curve.

**Test an anomalous ledger** — Enter `CC-IT-041` (or any ID ending in an odd digit). The system generates a manipulated dataset. You will see a red alert banner and the visualization will clearly show the divergence from natural financial patterns.

![Dashboard showing Benford's Law anomaly detection analysis](assets/screenshots/demo_analysis.png)
*The dashboard highlighting a significant deviation from Benford's Law, indicating potential ledger manipulation.*

---

## Why This Matters — Wirtschaftsinformatik Perspective

This application demonstrates that true Wirtschaftsinformatik is more than CRUD applications; it is about leveraging computer science to solve complex business risks. By isolating the mathematical signal from operational noise, this tool shifts financial controlling from a reactive reporting function into a proactive, investigative force.

The forensic engine exploits a fundamental property of naturally occurring data: amounts drawn from real operational activity span multiple orders of magnitude and inherently follow the logarithmic digit distribution described by Benford's Law. Human-fabricated numbers, by contrast, cluster around psychologically comfortable mid-range values — producing a statistical fingerprint that this system is designed to expose.
