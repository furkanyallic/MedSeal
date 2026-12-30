# MedSeal — Distributed Pharmaceutical Cold-Chain Telemetry, Anomaly Detection & Tamper-Evident Audit API

**CENG 465 Distributed Computing Project**  
**Team:** Furkan Yallıç (`22118080070`) & Türkay Aydoğan (`23118080010`)

---

## 1. Mimari Özet

MedSeal, ilaç ve aşı soğuk zincir taşımacılığında yüksek frekanslı IoT telemetri verilerini asenkron olarak toplayan, **USP `<1079>` Arrhenius Mean Kinetic Temperature (MKT)** ile kümülatif termal stresi hesaplayan ve her kaydı **HMAC-SHA256 hash zinciriyle** mühürleyerek veritabanı düzeyindeki tahrifatları (`UPDATE`/`DELETE`) matematiksel olarak yakalayan dağıtık bir RESTful Web Servisidir.

* **Ağ İzolasyonu (`docker-compose.yml`):**
  * `public_net`: Dış dünyaya tek giriş kapısı olan **Nginx Load Balancer (`:8080`)**, Python IoT Simülatörleri ve API replikalarının ön yüzü.
  * `internal_net` (`internal: true`): **PostgreSQL 16**, **Redis 7**, **RabbitMQ (+ DLQ)** ve yatay ölçeklenebilir **Audit Worker** konteynerleri.
* **Tek Kod Tabanı, İki Rol (Spring Profiles):**
  * `SPRING_PROFILES_ACTIVE=api`: Stateless REST Controller'lar, JWT/RBAC güvenlik katmanı, Redis rate-limit & idempotency ve RabbitMQ publisher (`medseal-api-1`, `medseal-api-2`).
  * `SPRING_PROFILES_ACTIVE=worker`: RabbitMQ `telemetry.ingest` kuyruğunu paralel tüketen, `SELECT ... FOR UPDATE` ile sevkiyat zincirini kilitleyip HMAC-SHA256 mühürleyen ve anomali/MKT hesaplayan işçiler (`medseal-worker` x2..N).

---

## 2. Klasör ve Paket Yapısı

```text
MedSeal_DistrubutedSystems/
├── docker-compose.yml               # Ana dağıtık topoloji (public_net & internal_net)
├── docker-compose.override.yml      # Geliştirme/demo için localhost DB & RabbitMQ UI portları
├── .env.example                     # Örnek ortam değişkenleri ve kriptografik anahtarlar
├── nginx/
│   └── nginx.conf                   # Round-robin yük dengeleme ve pasif failover ayarı
├── backend/                         # Spring Boot 3.3 (Java 21) — API & Worker ortak projesi
│   ├── Dockerfile                   # Multi-stage Maven + JRE 21 Alpine build
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/medseal/
│       │   ├── config/              # Security, OpenAPI/Swagger, RabbitMQ+DLQ, X-Instance-Id
│       │   ├── security/            # Role enum, JWT servisi ve filtreleri
│       │   ├── user/                # Kullanıcı entity, repo ve auth/me endpoint'leri
│       │   ├── sla/                 # Sıcaklık SLA profilleri (örn. Aşı 2-8°C)
│       │   ├── shipment/            # Sevkiyat yaşam döngüsü (CREATED->IN_TRANSIT->DELIVERED->SEALED)
│       │   ├── telemetry/           # Ingestion API (api profili) & RabbitMQ Consumer (worker profili)
│       │   ├── ledger/              # HMAC-SHA256 zincirleme ve /verify-integrity doğrulayıcı
│       │   ├── analytics/           # Arrhenius MKT motoru, ExcursionDetector, Rapor & KPI
│       │   ├── alert/               # Termal ihlal alarmları ve müdahale (acknowledge) akışı
│       │   ├── health/              # /api/v1/health/distributed küme sağlık kontrolü
│       │   └── common/              # Global hata yakalayıcı (@RestControllerAdvice)
│       └── main/resources/
│           ├── application.yml
│           └── db/migration/
│               └── V1__init.sql     # Flyway PostgreSQL 16 şeması ve idempotency kısıtları
└── simulator/                       # 5 kamyonlu Python IoT telemetri ve arıza simülatörü
    ├── Dockerfile
    ├── requirements.txt
    └── simulator.py
```

---

## 3. Hızlı Başlangıç (Çalıştırma)

```powershell
# 1. İlk kurulumda .env dosyanız yoksa örnekten kopyalayın:
Copy-Item .env.example .env

# 2. Tüm dağıtık kümeyi derleyip ayağa kaldırın (Postgres, Redis, RabbitMQ, 2x API, 2x Worker, Nginx):
docker compose up -d --build

# 3. Konteyner sağlık durumlarını kontrol edin:
docker compose ps
```

### Erişim Adresleri
* **Swagger UI (OpenAPI 3):** http://localhost:8088/swagger-ui.html
* **Dağıtık Küme Sağlığı (Endpoint #18):** http://localhost:8088/api/v1/health/distributed
* **RabbitMQ Management UI (Geliştirme/Demo):** http://localhost:15673 *(Kullanıcı/Şifre: `.env` içindeki `medseal` / `medseal_mq_pass`)*
* **Yerel Geliştirme Portları (`localhost`):** PostgreSQL `5433`, Redis `6380`, RabbitMQ AMQP `5673` *(diğer yerel projelerle çakışmaması için kaydırılmıştır; konteynerler kendi aralarında standart iç portlarla konuşur)*.

### Yatay Ölçekleme ve Simülatör Komutları
```powershell
# Worker sayısını canlıda 4'e çıkarma:
docker compose up -d --scale medseal-worker=4

# Python 5 kamyonluk IoT simülatörünü başlatma:
docker compose --profile sim up -d --build iot-simulator
```

---

## 4. Uygulama Planı ve Ekip Çalışma Rehberi (Furkan & Türkay)

Detaylı mimari kararlar, endpoint tablosu ve 5 günlük geliştirme takvimi için repo kök dizinindeki **[`PLAN.md`](PLAN.md)** dosyasına bakabilirsiniz.

Kod çakışması (merge conflict) yaşamamak için paketler birbirinden bağımsız tasarlanmıştır:
* **Furkan — Altyapı, Güvenlik, Sevkiyat, Ingestion & Kriptografik Zincir:** `config/`, `security/`, `user/`, `shipment/`, `telemetry/api/`, `ledger/`, `health/`
* **Türkay — SLA Profilleri, Termal Anomali, MKT Analitik, Alarmlar, Raporlama, Simülatör & Testler:** `sla/`, `analytics/`, `alert/`, `telemetry/` (geçmiş sorgulama & worker alarm/MKT entegrasyonu), `simulator/`, `src/test/`
* Sunum hakimiyeti için her iki ekip üyesi de hem **Nginx failover / Worker ölçekleme** hem de **PostgreSQL üzerinde canlı tahrifat (`UPDATE`) ve `/verify-integrity` yakalama** senaryolarını kendi bilgisayarında çalıştırabilmelidir.
