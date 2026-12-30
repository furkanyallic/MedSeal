# MedSeal: Proje Uygulama Planı (CENG 465)

> Bu doküman, proposal'da söz verdiğimiz sistemi **nasıl** inşa edeceğimizi, **kimin neyi** yapacağını ve proposal'daki **mantık hatalarını nasıl düzelttiğimizi** anlatır. Bütün çalışmayı bu plana göre yürüteceğiz.

---

## 1. Hedef: Ne Teslim Edeceğiz?

Arayüzü olmayan, **Docker Compose ile tek komutta ayağa kalkan** dağıtık bir REST API sistemi teslim edeceğiz. Sistem şunları yapacak:

1. Python simülatörlerinden gelen soğuk zincir telemetrisini (sıcaklık, nem, konum) **asenkron** olarak alacak: Nginx, 2 API kopyası, Redis ve RabbitMQ üzerinden.
2. Paralel çalışan Worker'larla ihlal tespit edecek, **MKT** hesaplayacak ve her kaydı **hash zincirine** mühürleyecek.
3. Denetçiye, verinin sonradan değiştirilip değiştirilmediğini kanıtlayan bir doğrulama endpoint'i sunacak.
4. Sunumda 3 canlı demo yapılacak: **yük ve ölçekleme**, **node çökmesi ve failover**, **tahrifat tespiti**.

**Arayüz yok.** İstemci olarak Swagger UI, Postman koleksiyonu, RabbitMQ Management UI ve Python simülatörleri kullanılacak.

---

## 2. Kullanıcı Onayı Gereken Kararlar

> [!IMPORTANT]
> Aşağıdaki **Bölüm 4**'te proposal'a göre bazı tasarım düzeltmeleri öneriyorum. Endpoint sayısı (18), teknoloji yığını ve genel mimari **değişmiyor**. Değişen şeyler, sistemin mantıksal olarak savunulabilir olmasını sağlayan iç detaylar. Final raporunda bu değişiklikleri "Design Refinements" başlığıyla gerekçeleriyle yazacağız. Bu hocanın gözünde artı puandır.

> [!WARNING]
> En kritik düzeltme **D1 (Anchoring / HMAC)**. Proposal'daki saf SHA-256 zinciri, veritabanı yöneticisi zincirin **tamamını baştan hesaplarsa** tahrifatı yakalayamaz. Hoca bunu sorarsa proje çöker. Bu düzeltme zorunlu kabul edilmeli.

---

## 3. Netleşen Kararlar

| Konu | Karar |
|---|---|
| Süre | **4–5 gün.** Takvim Bölüm 9'da 5 güne sıkıştırıldı. |
| Java tecrübesi | Az. Kodun büyük kısmı AI yardımıyla yazılacak. Her adımın sonunda "bu dosya ne yapıyor" açıklaması verilecek. |
| Kod inceleme | Karşılıklı onay şartı **kaldırıldı.** Yerine her günün sonunda 15 dakikalık "ne yaptım" senkronu yapılacak. |
| Docker | İkinizde de kurulu. |
| Repo | GitHub'da açılacak, `git clone` ile yerel klasöre alınacak. Bu klasör çalışma alanı (workspace) olarak açılacak. |

---

## 4. Proposal'daki Mantık Hataları ve Yapılan Düzeltmeler

Her düzeltme için önce sorunu, sonra çözümü ve gerekçesini yazıyorum. **İkiniz de bu tabloyu ezbere bilmelisiniz.** Sunumda "neden böyle yaptınız?" sorusunun cevabı burada.

| # | Proposal'da ne yazıyor | Sorun | Düzeltme |
|---|---|---|---|
| **D1** | Saf `SHA-256(... ‖ H(n-1))` zinciri | DBA bir kaydı değiştirip **sonraki tüm hash'leri yeniden hesaplarsa** zincir yine "sağlam" görünür. Saf SHA-256 anahtarsızdır, herkes hesaplayabilir. Sondaki kayıtları silmek de yakalanmaz. | **(a)** Hash yerine **HMAC-SHA256** kullanılacak. Gizli anahtar veritabanında değil, uygulamanın ortam değişkeninde (`MEDSEAL_LEDGER_KEY`) duracak. DB'ye erişen kişi anahtarı bilmediği için zinciri yeniden üretemez. **(b) Seal (mühür):** Sevkiyat `SEALED` olduğunda son hash ve toplam kayıt sayısı (`sealHash`, `recordCount`) üretilip compliance raporunda denetçiye verilecek. Sondan silme bu sayede yakalanır. |
| **D2** | Formülde `seq` var, worker'lar paralel çalışıyor | Aynı sevkiyatın 2 paketi aynı anda 2 worker'a düşerse ikisi de aynı `H(n-1)`'i okur ve zincir **çatallanır**. Ayrıca cihazın gönderdiği `seq`, ağ gecikmesi yüzünden sırasız gelebilir. | İki ayrı numara tutulacak. **`deviceSeq`**: cihazın sayacı, sadece tekilleştirme için kullanılır. **`chainIndex`**: worker'ın atadığı zincir sırası. Worker, kayıt eklerken sevkiyat satırını **`SELECT … FOR UPDATE`** (pessimistic lock) ile kilitler ve `chainIndex = last + 1` atar. Farklı sevkiyatlar yine tamamen paralel işlenir. |
| **D3** | Duplicate önleme sadece Redis'te | RabbitMQ **at-least-once** teslimat yapar. Worker mesajı işleyip ACK atmadan çökerse mesaj tekrar gelir ve Redis kontrolü API'de olduğu için kayıt iki kez yazılır. | **İki katmanlı idempotency.** API'de Redis `SETNX idem:{deviceId}:{deviceSeq}` (TTL 24 saat) kullanılır. DB'de `UNIQUE(shipment_id, device_seq)` constraint'i olur ve worker duplicate'i sessizce atlar. |
| **D4** | Lifecycle iki yerde farklı: `CREATED, IN_TRANSIT, DELIVERED, COMPROMISED` ve endpoint 9'da `SEALED` | Durumlar tutarsız, `COMPROMISED`'ı kimin atayacağı belirsiz. | Tek bir durum makinesi tanımlanacak: `CREATED → IN_TRANSIT → DELIVERED → SEALED`. **`COMPROMISED` bir durum değil, bayrak (`compromised=true`) olacak.** Worker, kümülatif ihlal süresi SLA'deki `maxExcursionMinutes`'ı aşınca bunu otomatik set eder. Yanlış geçişler (ör. `CREATED → SEALED`) `409 Conflict` döner. |
| **D5** | Register: "Public / Admin" | Herkes kendini `AUDITOR` veya `ADMIN` olarak kaydedebilir. Bu, rol ayrımını anlamını yok eder. | Public kayıt sadece `PRODUCER` ve `LOGISTICS` rolleri için açık olacak. `AUDITOR` ve `ADMIN` hesaplarını yalnızca ADMIN açabilecek. İlk ADMIN, uygulama açılırken seed ile oluşturulacak. |
| **D6** | Birçok GET endpoint'i "Authenticated" | A nakliye firması, B firmasının sevkiyatlarını ve alarmlarını görebilir. Bu ticari sır ihlalidir. | **Veri kapsamı (data scoping):** PRODUCER sadece kendi oluşturduğu sevkiyatları görür. LOGISTICS sadece kendisine atanan sevkiyatları görür. AUDITOR ve ADMIN hepsini görür. Bu kural Service katmanında tek bir yerde uygulanacak. |
| **D7** | "Nginx health-aware / failover routing via Actuator" | Açık kaynak Nginx **aktif health check yapamaz** (bu NGINX Plus özelliği). | Doğru ifade şu: Nginx **pasif failover** yapar (`max_fails`, `fail_timeout`, `proxy_next_upstream`). Actuator `/actuator/health` endpoint'ini **Docker healthcheck** kullanır. Demo da tam olarak budur: bir API kopyası ölünce istekler diğerine akar. |
| **D8** | Login "access/refresh tokens" üretir | Refresh token; rotasyon, iptal ve saklama gerektirir. Ek karmaşıklık getirir, ders kazanımı düşüktür. | Sadece **access token** (60 dk) kullanılacak. Refresh token "future work" olarak not edilecek. |
| **D9** | Sensör, "LOGISTICS (Device)" JWT'si ile veri gönderiyor | Kabul edilebilir ama cihaz kimliği kayıtta belirsiz kalıyor. | Simülatör, LOGISTICS rolünde bir **cihaz hesabıyla** login olur. Her pakette `deviceId` bulunur ve API, cihazın bu sevkiyata atanmış nakliyeciye ait olup olmadığını kontrol eder. Böylece ayrı bir rol eklenmez ve "4 rol" sözü korunur. |
| **D10** | "Connectivity alerts" ve "DLQ replay" | Bağlantı alarmı için zamanlanmış bir görev gerekir. Birden çok worker varsa görev her worker'da çalışır ve alarm çoğalır. Replay için endpoint tanımlanmamış. | **Bağlantı alarmı:** Worker'larda `@Scheduled` görev olacak ve **Redis kilidiyle** (`SET lock NX PX`) yalnızca bir worker çalıştıracak. Bu, ders kapsamında güzel bir "distributed lock" örneğidir. **DLQ replay:** Önce RabbitMQ Management UI ile yapılacak; zaman kalırsa `POST /api/v1/admin/dlq/replay` (bonus 19. endpoint) eklenecek. |
| **D11** | "Real-time excursion duration" | Batch endpoint'iyle gelen eski paketler, zaman sırası dışında gelir. | Canlı alarmlar paket geldikçe üretilir. **Resmi ihlal süresi ve MKT, compliance raporunda `recorded_at`'e göre sıralanmış veriden** yeniden hesaplanır. Rapor her zaman doğrudur, canlı özet ise yaklaşıktır. Bu ayrım dürüstçe belgelenecek. |

> [!NOTE]
> **Değişmeyenler:** Spring Boot 3 / Java 21, PostgreSQL 16, Redis 7, RabbitMQ ve DLQ, Nginx, Docker Compose ile `public_net`/`internal_net` ayrımı, 4 rol, 18 endpoint, MKT ve Python simülatörler. Proposal'a verdiğimiz sözlerin hepsi tutuluyor.

---

## 5. Mimari

```mermaid
flowchart LR
  subgraph PUB["public_net"]
    SIM["iot-sim-1..5 (Python)"]
    CLI["Swagger / Postman"]
    NGX["nginx :80"]
  end
  subgraph INT["internal_net (host portu yok)"]
    API1["medseal-api #1"]
    API2["medseal-api #2"]
    RMQ["RabbitMQ + DLQ"]
    W1["worker #1"]
    W2["worker #2..N"]
    RDS["Redis 7"]
    PG["PostgreSQL 16"]
  end
  SIM -->|"POST /telemetry"| NGX
  CLI --> NGX
  NGX --> API1
  NGX --> API2
  API1 --> RDS
  API2 --> RDS
  API1 -->|"publish"| RMQ
  API2 -->|"publish"| RMQ
  RMQ --> W1
  RMQ --> W2
  W1 --> PG
  W2 --> PG
  W1 --> RDS
  API1 --> PG
  API2 --> PG
```

> Nginx iki ağa da bağlı olacak, çünkü köprü görevi görüyor. API konteynerleri de `public_net`'e bağlanır ama host'a port açmaz. Dışarıya açık **tek port Nginx'in :80 portu** olacak. Geliştirme sırasında Swagger ve RabbitMQ UI için `docker-compose.override.yml` ile geçici port açılabilir.

### 5.1 Telemetri Akışı (sistemin kalbi)

```mermaid
sequenceDiagram
  participant S as Simulator
  participant N as Nginx
  participant A as API (replica)
  participant R as Redis
  participant Q as RabbitMQ
  participant W as Worker
  participant P as PostgreSQL
  S->>N: POST /api/v1/telemetry (JWT, deviceId, deviceSeq)
  N->>A: round-robin
  A->>R: rate limit (INCR + EXPIRE)
  A->>R: SETNX idem:device:seq
  alt duplicate
    A-->>S: 200 (already accepted)
  else new
    A->>Q: publish telemetry.ingest
    A-->>S: 202 Accepted
  end
  Q->>W: deliver
  W->>P: BEGIN; SELECT shipment FOR UPDATE
  W->>P: INSERT record (chainIndex, prevHash, hmac)
  W->>P: excursion check, INSERT alert if needed; COMMIT
  W->>R: live summary update (lastTemp, MKT sums)
  W-->>Q: ACK (hata olursa retry 3x, sonra DLQ)
```

### 5.2 Kod Yapısı: 1 Java Projesi + 1 Python Script'i

Tek bir Spring Boot projesi yazılacak, iki **Spring Profile** ile çalışacak:
- `api` profili: Controller'lar ve publisher yüklenir. `@RabbitListener` yüklenmez.
- `worker` profili: Listener'lar ve scheduler yüklenir. Web sunucusu çalışır ama sadece actuator içindir.

```text
medseal/
├── docker-compose.yml
├── docker-compose.override.yml      # geliştirme için portlar
├── .env.example                     # JWT_SECRET, MEDSEAL_LEDGER_KEY, DB şifreleri
├── nginx/nginx.conf
├── backend/                         # Spring Boot 3, Java 21, Maven
│   ├── Dockerfile                   # multi-stage build
│   └── src/main/java/com/medseal/
│       ├── config/                  # Security, RabbitTopology, Redis, OpenAPI
│       ├── security/                # JwtService, JwtFilter, Role
│       ├── user/                    # entity, repo, service, controller
│       ├── sla/
│       ├── shipment/                # durum makinesi, scoping
│       ├── telemetry/
│       │   ├── api/                 # TelemetryController, IngestService (profile=api)
│       │   └── worker/              # TelemetryListener, LedgerService (profile=worker)
│       ├── ledger/                  # HmacChain, IntegrityVerifier
│       ├── analytics/               # MktCalculator, ExcursionDetector, ReportService, KpiService
│       ├── alert/
│       ├── health/                  # DistributedHealthController
│       └── common/                  # hata yönetimi (@ControllerAdvice), DTO'lar
├── simulator/
│   ├── Dockerfile
│   └── simulator.py                 # TRUCK_ID, SHIPMENT_ID, FAULT_MODE env ile
├── postman/MedSeal.postman_collection.json
├── scripts/demo-*.ps1               # demo senaryoları
└── .github/workflows/ci.yml
```

Docker Compose ile ayağa kalkan konteynerler: `nginx` ×1, `medseal-api` ×2, `medseal-worker` ×2 (`--scale` ile 4'e çıkar), `postgres`, `redis`, `rabbitmq:3-management`, `iot-sim-1..5`. Toplam yaklaşık 13 konteyner, **2 kod tabanı**.

---

## 6. Veri Modeli

```mermaid
erDiagram
  USERS ||--o{ SHIPMENTS : "creates (producer)"
  USERS ||--o{ SHIPMENTS : "carries (logistics)"
  SLA_PROFILES ||--o{ SHIPMENTS : governs
  SHIPMENTS ||--o{ TELEMETRY_RECORDS : has
  SHIPMENTS ||--o{ ALERTS : raises
  USERS {
    bigint id
    string email
    string password_hash
    string role
    string organization
  }
  SLA_PROFILES {
    bigint id
    string name
    decimal min_temp
    decimal max_temp
    int max_excursion_minutes
  }
  SHIPMENTS {
    bigint id
    bigint producer_id
    bigint carrier_id
    bigint sla_profile_id
    string status
    boolean compromised
    bigint last_chain_index
    string last_hash
    string seal_hash
    int excursion_minutes
  }
  TELEMETRY_RECORDS {
    bigint id
    bigint shipment_id
    string device_id
    bigint device_seq
    bigint chain_index
    decimal temperature
    decimal humidity
    double lat
    double lon
    timestamp recorded_at
    string prev_hash
    string hash
  }
  ALERTS {
    bigint id
    bigint shipment_id
    string type
    string severity
    string status
    string note
    timestamp created_at
  }
```

Kısıtlar:
- `UNIQUE(shipment_id, device_seq)` (D3)
- `UNIQUE(shipment_id, chain_index)` (D2 için ikinci güvence)
- Şema yönetimi **Flyway** ile yapılacak (`V1__init.sql`). `ddl-auto` yerine Flyway kullanmak, sürümlenebilir ve savunulabilir bir şema sağlar.

### 6.1 Hash Zinciri (D1 + D2)

```text
payload(n) = shipmentId | chainIndex | deviceId | deviceSeq | temp | humidity | recordedAt(ISO-8601) | prevHash
hash(n)    = HMAC_SHA256(MEDSEAL_LEDGER_KEY, payload(n))   // hex
prevHash(0)= "GENESIS"
```

**Doğrulama (`verify-integrity`):** Kayıtlar `chain_index`'e göre okunur ve her biri için 3 kontrol yapılır:
1. `prev_hash == önceki.hash` mi?
2. Yeniden hesaplanan HMAC, `hash` ile eşleşiyor mu?
3. `chain_index` boşluksuz artıyor mu?

Sevkiyat `SEALED` ise ayrıca `seal_hash == son.hash` ve kayıt sayısı kontrol edilir. Örnek yanıt: `{ valid:false, firstBrokenIndex:48, reason:"HASH_MISMATCH" }`.

> [!NOTE]
> Sayıların string'e çevrilmesi **deterministik** olmalı. Örneğin `BigDecimal.toPlainString()` ve sabit scale kullanılmalı. Aksi halde `5.0` ile `5.00` farklı hash üretir ve sahte "tahrifat" uyarıları çıkar. Bu, tipik bir tuzaktır.

### 6.2 MKT (Arrhenius, USP <1079>)

$$
T_{K} = \frac{\Delta H / R}{-\ln\left(\frac{1}{n}\sum_{i=1}^{n} e^{-\Delta H / (R\,T_i)}\right)}
$$

ΔH/R ≈ 10000 K alınacak (ΔH = 83.144 kJ/mol). Sıcaklıklar Kelvin'e çevrilir, sonuç °C'ye geri çevrilir. Canlı hesap için Redis'te sevkiyat başına `n` ve `Σe^{-ΔH/RT}` artımlı olarak tutulur. Böylece her pakette O(1) güncelleme yapılır. Raporda ise MKT DB'den baştan hesaplanır.

### 6.3 RabbitMQ Topolojisi

```text
exchange  medseal.telemetry (direct)  --rk: ingest-->  queue telemetry.ingest
                                                           x-dead-letter-exchange = medseal.dlx
exchange  medseal.dlx (direct)        --rk: ingest-->  queue telemetry.ingest.dlq
```

Retry, Spring AMQP `RetryInterceptor` ile yapılacak: 3 deneme, exponential backoff 1s → 2s → 4s, sonra `RejectAndDontRequeue` ile mesaj DLQ'ya düşer. Worker `prefetch=10` ve manuel ACK ile çalışacak.

---

## 7. Endpoint Listesi (18 + 1 bonus) ve Sahipleri

| # | Endpoint | Roller | Sahip |
|---|---|---|---|
| 1 | `POST /auth/register` | Public (PRODUCER/LOGISTICS), ADMIN (hepsi) | **Furkan** |
| 2 | `POST /auth/login` | Public | **Furkan** |
| 3 | `GET /users/me` | Auth | **Furkan** |
| 4 | `POST /sla-profiles` | PRODUCER, ADMIN | Türkay |
| 5 | `GET /sla-profiles` | Auth | Türkay |
| 6 | `POST /shipments` | PRODUCER | **Furkan** |
| 7 | `GET /shipments` (filtre, sayfalama, scoping) | Auth | **Furkan** |
| 8 | `GET /shipments/{id}` (Redis canlı özet) | Auth | **Furkan** |
| 9 | `PATCH /shipments/{id}/status` (durum makinesi + seal) | LOGISTICS, ADMIN | **Furkan** |
| 10 | `POST /telemetry` | LOGISTICS | **Furkan** |
| 11 | `POST /telemetry/batch` | LOGISTICS | **Furkan** |
| 12 | `GET /shipments/{id}/telemetry` | Auth | Türkay |
| 13 | `GET /alerts` | Auth | Türkay |
| 14 | `PATCH /alerts/{id}/acknowledge` | LOGISTICS, PRODUCER | Türkay |
| 15 | `GET /shipments/{id}/verify-integrity` | AUDITOR, PRODUCER | **Furkan** |
| 16 | `GET /reports/shipments/{id}/compliance` | AUDITOR, PRODUCER | Türkay |
| 17 | `GET /statistics/kpi` | AUDITOR, ADMIN | Türkay |
| 18 | `GET /health/distributed` | ADMIN | **Furkan** |
| 19* | `POST /admin/dlq/replay` (bonus) | ADMIN | Türkay |

Tüm path'ler `/api/v1` ile başlar.

---

## 8. İş Bölümü (Furkan & Türkay)

> [!IMPORTANT]
> Final raporundaki Contribution tablosu bu dağılıma göre yazılacak. Kod çakışması yaşanmaması için sorumluluklar bağımsız paketlere ayrılmıştır: **Altyapı, güvenlik, sevkiyat yaşam döngüsü, asenkron veri alımı (ingestion), kuyruk topolojisi ve HMAC hash zinciri/doğrulama** Furkan'da; **sıcaklık SLA profilleri, termal ihlal ve alarm motoru, MKT analitik/raporlama katmanı, IoT simülatörü ve test doğrulamaları** Türkay'dadır.

| Alan | Furkan | Türkay |
|---|---|---|
| Docker Compose, ağlar, Nginx, Dockerfile'lar, `.env` | ✅ | |
| Flyway şeması, entity'ler, repository'ler | ✅ | gözden geçirir |
| Spring Security, JWT, RBAC, data scoping (D5, D6) | ✅ | |
| Sevkiyat (Shipment) CRUD ve durum makinesi (D4) | ✅ | |
| Sıcaklık SLA Profilleri CRUD (#4, #5) | | ✅ |
| Telemetri ingestion: rate limit, idempotency (D3), publish | ✅ | |
| RabbitMQ topolojisi: exchange, queue, DLX, retry config | ✅ | |
| Worker iskeleti: listener, lock, chainIndex (D2) | ✅ | |
| HMAC zincir ve `verify-integrity`, seal (D1) | ✅ | |
| `/health/distributed`, Actuator, healthcheck'ler | ✅ | |
| Global hata yönetimi, OpenAPI yapılandırması | ✅ | |
| Excursion detector, alarm üretimi, `compromised` bayrağı | | ✅ |
| MKT hesaplayıcı (canlı Redis ve rapor) | | ✅ |
| Alerts, telemetry geçmişi, compliance raporu, KPI endpoint'leri | | ✅ |
| Bağlantı alarmı scheduler'ı ve Redis distributed lock (D10) | | ✅ |
| Python simülatör (5 kamyon, fault modu) | | ✅ |
| JUnit testleri (MKT, HMAC zincir, durum makinesi) | yazdığı kod için | ✅ |
| Postman koleksiyonu, demo script'leri, CI | CI | ✅ |
| Final rapor ve sunum | ortak | ortak |

> [!TIP]
> **Hakimiyet için en az çaba:** Her günün sonunda 15 dakika boyunca birbirinize o gün eklenen akışı anlatın. 5. günden önce Bölüm 11'deki tabloyu ikiniz de okuyun. Sunumda hoca rastgele birine "hash zincirini anlat" veya "DLQ'yu göster" diyebilir.

---

## 9. Takvim: 5 Günlük Sprint

> [!IMPORTANT]
> Süre kısa olduğu için iskeletin büyük kısmını (Docker, proje yapısı, entity'ler, güvenlik) **AI ile tek seferde** üreteceğiz. Siz anlamaya ve iş mantığına odaklanacaksınız. Branch/PR süreci yok: herkes kendi paketinde çalışır, sık sık `main`'e push eder. Çakışma riski düşüktür, çünkü paketler ayrı.

| Gün | Furkan | Türkay | Gün sonu "çalışıyor" kriteri |
|---|---|---|---|
| **1** | Repo, `docker-compose.yml`, Nginx, Dockerfile, Spring iskeleti, profiller, Flyway şeması, entity'ler, JWT + RBAC, #1–3 | `MktCalculator` + test (saf Java), `ExcursionDetector` (saf sınıf), `simulator.py` taslağı | `docker compose up` sonrası tüm servisler healthy; login token dönüyor; MKT testi geçiyor |
| **2** | Shipment CRUD, scoping, durum makinesi (#6–9); RabbitMQ topolojisi ve DLQ; ingestion #10–11 (rate limit, idempotency, 202) | SLA Profile CRUD (#4–5); simülatörün login → shipment → paket akışı; alarm entity'si ve servisi; #12, #13, #14 | Simülatör paket atıyor, mesajlar kuyruğa düşüyor (RabbitMQ UI'da görülüyor) |
| **3** | Worker listener: `FOR UPDATE` kilidi, chainIndex, HMAC kayıt; #15 verify-integrity; SEALED → seal | Worker'a excursion ve `compromised` entegrasyonu; Redis canlı özet (son sıcaklık, MKT toplamları) | 5 kamyon çalışıyor, zincir boşluksuz, arızalı kamyonda CRITICAL alarm var, elle `UPDATE` yapınca verify tahrifatı yakalıyor |
| **4** | #18 health/distributed; failover, DLQ ve worker-kill testleri; hata düzeltmeleri | #16 compliance raporu, #17 KPI; Postman koleksiyonu; unit testler (HMAC, verify, durum makinesi) | 18 endpoint Swagger'da çalışıyor; 7 demonun hepsi bir kez başarıyla yapıldı |
| **5** | Demo script'leri, rapordaki mimari ve "Design Refinements" bölümü | Rapordaki test/sonuç bölümü, ekran görüntüleri | Sunum provası; ikiniz de her demoyu tek başına yapabiliyor |

> [!CAUTION]
> **Zaman darlığı nedeniyle kapsamdan çıkarılanlar** (raporda "Future Work" olarak yazılacak): #19 DLQ replay endpoint'i (replay RabbitMQ UI'dan gösterilecek), Testcontainers, bağlantı alarmı scheduler'ı (D10), GitHub Actions CI (zaman kalırsa 10 dakikada eklenir).
> **Yine yetmezse sırayla kesilecekler:** (1) batch endpoint'i basit tutmak, (2) Redis canlı MKT özeti (MKT sadece raporda hesaplanır).
> **Asla kesilmeyecekler:** HMAC zincir ve verify, kuyruk ve DLQ, 2 API ile Nginx failover, rol ayrımı, MKT raporu.

---

## 10. Doğrulama Planı

### Otomatik Testler
```powershell
cd backend; mvn -B verify             # unit testler (+ Testcontainers varsa entegrasyon)
docker compose up -d --build
docker compose ps                     # tüm servisler healthy olmalı
```

### Sunum Demoları (Manuel Doğrulama)
1. **Yük ve ölçekleme:** 5 simülatör çalışırken RabbitMQ UI'da kuyruk derinliği izlenir, ardından `docker compose up -d --scale medseal-worker=4` çalıştırılır ve kuyruğun hızla eridiği gösterilir.
2. **API failover:** `docker stop medseal-api-1` çalıştırılır. Simülatör loglarında hata olmadığı (Nginx ikinci kopyaya akıyor) ve `X-Instance` header'ının değiştiği gösterilir.
3. **Worker çökmesi:** İşlem sırasında `docker kill` ile bir worker öldürülür. ACK'lenmemiş mesajlar diğer worker'a geçer. Zincirde boşluk ve duplicate olmadığı #15 ile gösterilir.
4. **DLQ:** Bozuk JSON veya geçersiz sevkiyat id'li bir mesaj gönderilir. 3 retry sonrası mesajın DLQ'ya düştüğü UI'da ve #18'de gösterilir.
5. **Idempotency:** `FAULT_MODE=duplicate` modundaki kamyon aynı paketi tekrar yollar, DB'de tek kayıt olduğu gösterilir.
6. **Tahrifat:** `docker exec -it postgres psql` ile `UPDATE telemetry_records SET temperature=4.5 WHERE chain_index=48` çalıştırılır. #15 `firstBrokenIndex=48` döner. Ardından "DBA zinciri baştan hesaplasa ne olur?" sorusu yanıtlanır: anahtar DB'de olmadığı için hesaplayamaz (D1).
7. **Rol ayrımı:** AUDITOR'un PATCH denemesi 403, LOGISTICS-B'nin A'nın sevkiyatına erişimi 404 döner.

---

## 11. Herkesin Bilmesi Gerekenler (Sunum Savunma Listesi)

Her madde hocanın derste anlattığı kavramlarla eşleştirildi (Coulouris, Bölüm 1–2 slaytları):

| Kavram (slayt) | MedSeal'deki karşılığı |
|---|---|
| Indirect communication / message queues | RabbitMQ, API ile Worker'ı **zamandan ve mekândan bağımsız** kılar (decoupling) |
| Failure handling: detect, mask, tolerate | Healthcheck (detect), Nginx pasif failover ve RabbitMQ redelivery (mask), retry ve DLQ (tolerate) |
| Transparency (location, replication, failure) | İstemci sadece Nginx'i bilir. Kaç API veya worker olduğunu bilmez. Biri ölse de fark etmez |
| Concurrency | Aynı sevkiyat için `FOR UPDATE` kilidi, farklı sevkiyatlar paralel, Redis distributed lock |
| Scalability (horizontal) | Stateless API ve worker, `--scale` |
| Security: CIA | Confidentiality (JWT, RBAC, scoping), Integrity (HMAC zincir), Availability (replikalar, rate limit) |
| No global clock | Sıralama için cihaz saatine güvenmiyoruz. `chainIndex` sunucu tarafında atanıyor (D2) |
| Tier / proxy pattern | Simülatör ve Swagger (tier 1), Nginx proxy, API ve worker (tier 2), Postgres ve Redis (tier 3) |
| At-least-once vs exactly-once | Kuyruk at-least-once teslim eder, idempotency ile "effectively once" elde ediliyor (D3) |

---

## 12. Onay Sonrası İlk Adım

Plan onaylanırsa **Faz 1**'e geçeceğim:
- Proje klasörü
- `docker-compose.yml`, `nginx.conf`, `.env.example`
- Spring Boot iskeleti (profiller, Flyway şeması, entity'ler, Swagger)
- Simülatör iskeleti

Ardından `docker compose up` ile doğrulayıp her dosyanın ne işe yaradığını açıklayan bir walkthrough hazırlayacağım.
