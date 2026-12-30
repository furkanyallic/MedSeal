"""
MedSeal Heterogeneous IoT Cold-Chain Fleet Simulator
Simulates N concurrent refrigerated trucks streaming telemetry packets through Nginx.
Supports normal thermal profiles (2-8 °C), cooling-unit failure excursions, and
network retry duplicates to test Redis + PostgreSQL idempotency.
"""

import os
import random
import threading
import time
from datetime import datetime, timezone
import requests

API_BASE_URL = os.getenv("API_BASE_URL", "http://localhost:8088")
FLEET_SIZE = int(os.getenv("FLEET_SIZE", "5"))
INTERVAL_SECONDS = float(os.getenv("INTERVAL_SECONDS", "2.0"))
FAULT_TRUCK_INDEX = int(os.getenv("FAULT_TRUCK_INDEX", "5"))


def check_gateway():
    url = f"{API_BASE_URL}/api/v1/health/distributed"
    try:
        resp = requests.get(url, timeout=5)
        instance = resp.headers.get("X-Instance-Id", "unknown")
        print(f"[FleetInit] Connected via Nginx -> {instance} | Cluster: {resp.json().get('overallStatus')}")
        return True
    except Exception as exc:
        print(f"[FleetInit] Waiting for MedSeal gateway ({url}): {exc}")
        return False


def simulate_truck(truck_no: int):
    device_id = f"TRUCK-IOT-{truck_no:02d}"
    is_fault_truck = (truck_no == FAULT_TRUCK_INDEX)
    seq = 1
    current_temp = random.uniform(3.8, 5.4)

    while True:
        if is_fault_truck and seq > 5:
            # Gradual cooling unit failure -> triggers WARNING then CRITICAL thermal excursion
            current_temp = min(18.5, current_temp + random.uniform(0.8, 1.6))
        else:
            current_temp = max(2.4, min(7.4, current_temp + random.uniform(-0.3, 0.3)))

        packet = {
            "shipmentId": truck_no,
            "deviceId": device_id,
            "deviceSeq": seq,
            "temperature": round(current_temp, 2),
            "humidity": round(random.uniform(42.0, 58.0), 2),
            "latitude": round(39.9208 + truck_no * 0.01, 6),
            "longitude": round(32.8541 + seq * 0.001, 6),
            "recordedAt": datetime.now(timezone.utc).isoformat(),
        }

        print(f"[{device_id}] Prepared seq={seq} temp={packet['temperature']}°C fault={is_fault_truck}")
        # Phase 2/3: Authenticate as LOGISTICS device and POST to /api/v1/telemetry
        seq += 1
        time.sleep(INTERVAL_SECONDS)


def main():
    print(f"=== MedSeal Python IoT Fleet Simulator (trucks={FLEET_SIZE}, target={API_BASE_URL}) ===")
    for _ in range(15):
        if check_gateway():
            break
        time.sleep(2)

    threads = []
    for idx in range(1, FLEET_SIZE + 1):
        t = threading.Thread(target=simulate_truck, args=(idx,), daemon=True)
        t.start()
        threads.append(t)

    for t in threads:
        t.join()


if __name__ == "__main__":
    main()
