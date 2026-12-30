# 🔍 CVLens

[![CI](https://github.com/10sinan/cvlens/actions/workflows/ci.yml/badge.svg)](https://github.com/10sinan/cvlens/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-brightgreen)
![Build](https://img.shields.io/badge/build-Maven-blue)

**CVLens**, bir özgeçmişi (CV) bir iş ilanı metniyle karşılaştırarak ilandaki bilişim becerilerine göre **uyum yüzdesini** hesaplayan ve CV'de bulunmayan **eksik becerileri** listeleyen bir web uygulamasıdır. Yapılan analizlerin geçmişi H2 veritabanında saklanır.

> ✅ **Durum:** Puanlama motoru, PDF CV yükleme, ilan linkinden metin çekme, Gemini ile uygunluk puanı ve öneriler, H2 analiz geçmişi ve Thymeleaf arayüzü hazır. Unit / entegrasyon / Selenium E2E testleri, kapsam ve mutasyon kapıları ile Docker imajı CI'da çalışıyor. Her PR Gemini ile otomatik incelenir. Test stratejisi ve izlenebilirlik: [Doğrulama ve Geçerleme belgesi](docs/DOGRULAMA-GECERLEME.md). `main`'e birleşen her değişiklik, tüm aşamalar yeşilse GHCR'a yayımlanıp test ortamında doğrulanır.

---

## ✨ Özellikler

- 📄 CV ve iş ilanı metnini web formu üzerinden yapıştırma
- 📎 CV'yi PDF olarak yükleme (Apache PDFBox ile metne çevrilir; en fazla 5MB, şifreli/taranmış PDF'lerde anlaşılır hata)
- 🔗 İlanı link olarak verme (sayfa metni Jsoup ile çekilir; çekilemezse anlaşılır hata gösterilir ve metin yapıştırılabilir)
- 📊 İlandaki bilişim becerilerine dayalı uyum yüzdesi (Java, Docker, CI/CD...; "arıyoruz" gibi sıradan kelimeler sayılmaz); zorunlu beceriler %80, "Tercih Sebebi" gibi başlıkların altındakiler %20 ağırlıklı
- 🧩 Eksik becerilerin listelenmesi; beceri listesi `src/main/resources/skills.txt` dosyasındadır, bir satır ekleyerek genişletilir. `postgresql => sql` satırı "PostgreSQL bilen SQL de bilir" demektir
- 🤖 İsteğe bağlı Gemini değerlendirmesi: uygunluk puanı ve CV iyileştirme önerileri (anahtar yoksa veya kota dolarsa kelime puanıyla devam eder)
- 🗂️ Geçmiş analizlerin H2 veritabanında saklanması ve listelenmesi

## 🧱 Teknoloji Yığını

| Katman        | Teknoloji                                   |
|---------------|---------------------------------------------|
| Dil           | Java 21                                     |
| Framework     | Spring Boot (Web MVC)                       |
| Arayüz        | Thymeleaf                                   |
| Veri          | Spring Data JPA + H2                        |
| PDF           | Apache PDFBox 3                             |
| İlan linki    | Jsoup                                       |
| Yapay zekâ    | Google Gemini API (JDK `HttpClient` ile)    |
| Test          | JUnit 5, MockMvc, Selenium (Headless Chrome)|
| Test kalitesi | JaCoCo (kapsam), PIT (mutasyon testi)       |
| Build         | Maven (wrapper dahil)                       |
| Konteyner     | Docker (çok aşamalı imaj) + Docker Compose  |
| CI/CD         | GitHub Actions                              |

## 🏛️ Mimari

```mermaid
flowchart LR
    U([Kullanıcı / Tarayıcı]) --> C[Controller<br/>Thymeleaf view & REST]
    C --> S[Service<br/>İş mantığı]
    S -. isteğe bağlı .-> G[(Gemini API)]
    S --> R[Repository<br/>Spring Data JPA]
    R --> DB[(H2 Veritabanı)]
```

Katmanlar tek yönlü bağımlıdır: `Controller -> Service -> Repository`. Ayrıntılı kurallar için [AGENTS.md](AGENTS.md) dosyasına bakın.

## 🚀 CI/CD Pipeline

```mermaid
flowchart LR
    A([Push / Pull Request]) --> B[🧪 Unit Tests<br/>JUnit 5]
    B --> C[🔗 Integration Tests<br/>Spring Boot Test + H2<br/>JaCoCo, satır ≥ %80]
    B --> M[🧬 Mutasyon testi<br/>PIT, puan ≥ %95]
    C --> D[🌐 E2E Tests<br/>Selenium Headless Chrome]
    C --> DK[🐳 Docker<br/>İmaj build + /health duman testi]
    D --> E[🤖 AI Agent testi<br/>Gemini + Selenium]
    E --> F{main dalı mı?}
    M --> F
    DK --> F
    F -- Evet --> G[🚢 Deploy<br/>GHCR + doğrulama]
    F -- Hayır --> H([PR durumu raporlanır])

    B -. başarısız .-> X([❌ Pipeline durur])
    C -. başarısız .-> X
    M -. %95 altı .-> X
    D -. başarısız .-> X
    DK -. başarısız .-> X
    E -. kural ihlali .-> X
```

| Aşama              | Durum        | Açıklama                                              |
|--------------------|--------------|-------------------------------------------------------|
| Unit Tests         | ✅ Aktif     | Ayrı CI işi, zincirin ilk halkası (`.github/workflows/ci.yml`) |
| Integration Tests  | ✅ Aktif     | Spring Boot Test + H2 ile katmanlar arası testler; unit testlerden sonra çalışan ayrı CI işi (`@Tag("integration")`) |
| Test Kapsamı       | ✅ Aktif     | JaCoCo; unit ve entegrasyon testlerinin toplam kapsamı entegrasyon işinde ölçülür, satır kapsamı %80'in altındaysa CI kırmızı. Rapor CI artifact'ı (`jacoco-coverage-report`) ve iş özeti olarak yayımlanır |
| Mutasyon Testi     | ✅ Aktif     | PIT, `service` paketindeki koda mutant ekler; mutasyon puanı %95'in altındaysa CI kırmızı. Rapor CI artifact'ı (`pit-mutation-report`) ve iş özeti olarak yayımlanır |
| Selenium E2E       | ✅ Aktif     | Ayrı CI işi, entegrasyon testleri geçtikten sonra çalışır. Testler Page Object yapısıyla yazılır (`e2e/pages/HomePage`); başarısız testin ekran görüntüsü ve sayfa kaynağı CI artifact'ı (`e2e-screenshots`) olarak yüklenir |
| Docker             | ✅ Aktif     | Ayrı CI işi (entegrasyondan sonra, E2E ile paralel): imaj `docker compose` ile derlenip başlatılır, HEALTHCHECK beklenir, `scripts/docker-smoke-test.sh` `/health`, ana sayfa ve örnek bir analizi doğrular |
| AI Agent Testi     | ✅ Aktif     | Ayrı CI işi, E2E'den sonra çalışır: Gemini gereksinimlerden senaryo üretir, ajan bunları tarayıcıda dener, sonuçları ve logları yorumlatıp rapor yazar (iş özeti ve `ai-agent-report` artifact'ı) |
| AI Kod İncelemesi  | ✅ Aktif     | Gemini, her PR'ı AGENTS.md'ye göre inceleyip yorum bırakır (`ai-review.yml`); PR'ı engellemez |
| Deploy             | ✅ Aktif     | Yalnızca `main`'de ve tüm aşamalar yeşilse: imaj GitHub Container Registry'ye yüklenir, indirilip geçici test ortamında başlatılır, `/health` ve duman testiyle doğrulanır (`scripts/deploy.sh`). `latest` etiketini ancak doğrulanan imaj alır |

## 🛠️ Yerel Geliştirme

**Gereksinimler:** JDK 21 (Maven kurulu olması gerekmez, wrapper kullanılır).

```bash
# Testleri çalıştır
./mvnw test

# Uygulamayı başlat
./mvnw spring-boot:run
```

> E2E testleri için yerelde Chrome kurulu olmalıdır; Chrome yoksa bu testler yerelde atlanır (CI'da ise hata verir).

Test gruplarını ayrı çalıştırmak için:

```bash
./mvnw test -DexcludedGroups=e2e,integration -Djacoco.haltOnFailure=false   # sadece unit
./mvnw test -Dgroups=integration -Djacoco.skip=true   # sadece integration
./mvnw test -DexcludedGroups=e2e   # unit + integration, kapsam kapısıyla
./mvnw test -Dgroups=e2e -Djacoco.skip=true   # sadece Selenium E2E (kapsam kapısı olmadan)
```

**Test kapsamı (JaCoCo):** `./mvnw test` sonunda HTML rapor `target/site/jacoco/index.html` altında oluşur. Satır kapsamı %80'in altına düşerse build `BUILD FAILURE` ile kırılır. Eşik `pom.xml` içindeki `jacoco.minimum.line` özelliğindedir.

**Mutasyon testi (PIT):** `./mvnw test-compile pitest:mutationCoverage -Djacoco.skip=true` (yaklaşık 1 dk). Rapor `target/pit-reports/index.html` altında oluşur; eşik `pom.xml` içindeki `pit.mutationThreshold` özelliğindedir. Yavaş olduğu için `./mvnw test` içinde çalışmaz.

**AI test ajanı:** `AI_AGENT=true GEMINI_API_KEY=... ./mvnw test -Dtest=AiAgentTest -Djacoco.skip=true`. Rapor `target/ai-agent/report.md`. Anahtar yoksa yerelde yedek senaryolar çalışır; `AI_AGENT` tanımlı değilse test atlanır. Nasıl karar verdiği: [belge, bölüm 3.3](docs/DOGRULAMA-GECERLEME.md).

**AI inceleme kurulumu:** Repoya `GEMINI_API_KEY` adıyla bir Actions secret'ı ekleyin (ücretsiz anahtar: https://aistudio.google.com/apikey). Varsayılan model `gemini-flash-latest`; isterseniz `GEMINI_MODEL` repository variable'ı ile değiştirilebilir. Anahtar yoksa inceleme adımı atlanır; CI'daki `AI Agent Tests` işi ise kırılır ve Deploy çalışmaz.

**İlan linki sınırları:** Yalnızca `http`/`https` HTML sayfaları; toplam 10 sn, en fazla 2MB ve 3 yönlendirme. Güvenlik için (SSRF) localhost ve iç ağ adresleri reddedilir. Giriş isteyen veya içeriği JavaScript ile yüklenen sitelerde (ör. LinkedIn) metin çekilemeyebilir; bu durumda ilan metnini yapıştırın. Testler gerçek internete çıkmaz, yerel bir sahte sunucu (`support/FakeJobSite`) kullanır.

**Gemini değerlendirmesi:** Uygulamayı ücretsiz bir anahtarla (https://aistudio.google.com/apikey) başlatın ve formda "Yapay zekâ ile değerlendir" kutusunu işaretleyin:

```bash
GEMINI_API_KEY=anahtariniz ./mvnw spring-boot:run
```

- Anahtar yoksa, kota dolduysa veya Gemini 30 sn içinde yanıt vermezse analiz yine tamamlanır; kelime puanı ve nedeni gösterilir. Ana modelin (`gemini-flash-latest`) kotası dolduğunda, model yoğun olduğunda veya 20 sn içinde yanıt vermediğinde `gemini-flash-lite-latest` denenir. Ayarlar `application.properties` içinde `cvlens.gemini.*` altındadır.
- **Gizlilik:** Gemini'nin ücretsiz katman şartları kişisel bilgi gönderilmemesini ister ve gönderilen metinler Google tarafından incelenebilir. Bu yüzden metinler yalnızca kutu işaretlenirse gönderilir; e-posta, telefon, kimlik numarası, http/www linkleri ve bilinen profil linkleri (LinkedIn, GitHub vb.) önce gizlenir. İsim, adres ve `ayse.dev` gibi yalın site adresleri otomatik gizlenmez.
- Testler gerçek Gemini'ye bağlanmaz, yerel bir sahte sunucu (`support/FakeGemini`) kullanır.

### 🐳 Docker ile çalıştırma

JDK kurmadan, sadece Docker ile:

```bash
docker compose up --build -d                          # imajı derle ve başlat
GEMINI_API_KEY=anahtariniz docker compose up --build -d   # Gemini değerlendirmesiyle
CVLENS_PORT=18080 docker compose up --build -d        # 8080 doluysa başka port
scripts/docker-smoke-test.sh http://localhost:8080    # duman testi
docker compose down                                   # durdur
```

- `Dockerfile` iki aşamalıdır: `eclipse-temurin:21-jdk` içinde `./mvnw package` ile jar üretilir, `eclipse-temurin:21-jre` tabanlı küçük imajda root olmayan `cvlens` kullanıcısıyla çalışır. Jar Spring Boot katmanlarına ayrılır; kod değişince sadece küçük uygulama katmanı yeniden oluşur.
- İmaj derlenirken testler çalıştırılmaz (`-DskipTests`): testler CI'da imajdan önceki işlerde koşar, E2E için gereken Chrome da imajda yoktur. CI'daki Docker işi de ancak entegrasyon testleri geçtikten sonra çalışır.
- `GEMINI_API_KEY` imaja gömülmez, sadece çalışma anında ortam değişkeni olarak verilir.
- Sağlık durumu `HEALTHCHECK` ile `/health` üzerinden izlenir (`docker compose ps` → `healthy`).
- H2 bellek içidir: konteyner yeniden oluşturulunca analiz geçmişi silinir. `/h2-console` güvenlik gereği konteyner dışından gelen bağlantıları reddeder (H2'nin `webAllowOthers` varsayılanı kapalı).

Uygulama ayağa kalktıktan sonra:

| Adres                                   | Açıklama               |
|-----------------------------------------|------------------------|
| http://localhost:8080/                  | Analiz formu ve geçmiş |
| http://localhost:8080/health            | Sağlık kontrolü (JSON) |
| http://localhost:8080/h2-console        | H2 veritabanı konsolu  |

```bash
curl http://localhost:8080/health
# {"status":"UP","application":"cvlens"}
```

## 🧪 Doğrulama ve Geçerleme

| Ölçüt | Sonuç |
|---|---|
| Otomatik test | **920** (877 birim, 3 veri katmanı, 26 entegrasyon, 13 Selenium E2E, 1 AI Agent) |
| Satır / dal kapsamı (JaCoCo) | **%97,5** / **%97,3** (kapı: satır ≥ %80) |
| Mutasyon puanı (PIT) | **%98,6** (276 mutantın 272'si; kapı: ≥ %95) |
| Gereksinim izlenebilirliği | 10 fonksiyonel + 6 fonksiyonel olmayan gereksinimin her biri en az bir testle eşleşir |

Test seviyeleri, kullanılan teknikler (eşdeğerlik sınıfları, sınır değer analizi, sahte sunucular, Page Object), gereksinim → test matrisi, mutasyon testi önce/sonra sonuçları, bulunan hatalar ve bilinen sınırlamalar: **[docs/DOGRULAMA-GECERLEME.md](docs/DOGRULAMA-GECERLEME.md)**.

![Analiz sonucu](docs/images/02-analiz-sonucu.png)

## 📁 Proje Yapısı

```
cvlens/
├── .github/workflows/
│   ├── ci.yml                    # Testler: unit → integration → E2E → AI Agent → deploy; mutasyon ve Docker
│   └── ai-review.yml             # Gemini ile otomatik PR incelemesi
├── src/main/java/com/cvlens/
│   ├── CvlensApplication.java    # Spring Boot giriş noktası
│   ├── controller/               # HTTP katmanı (Health, Analysis)
│   ├── service/                  # İş mantığı (puanlama, PDF, ilan linki, Gemini)
│   ├── repository/               # Spring Data JPA
│   └── model/                    # AnalysisRecord entity
├── src/main/resources/
│   ├── application.properties
│   ├── skills.txt                # Puanlamada tanınan bilişim becerileri
│   └── templates/index.html      # Thymeleaf arayüzü
├── src/test/java/com/cvlens/
│   ├── service/                  # Unit testler
│   ├── repository/               # @DataJpaTest veri katmanı testleri
│   ├── integration/              # MockMvc + H2 entegrasyon testleri
│   ├── e2e/                      # Selenium headless Chrome testleri
│   └── agent/                    # Yapay zekâ test ajanı ve testleri
├── docs/
│   ├── DOGRULAMA-GECERLEME.md    # Test stratejisi, izlenebilirlik, kapsam ve mutasyon sonuçları
│   └── images/                   # Ekran görüntüleri (uygulama, JaCoCo, PIT)
├── scripts/docker-smoke-test.sh  # Çalışan konteynere duman testi
├── scripts/deploy.sh             # Yayınlanan imajı indirip başlatır ve doğrular
├── Dockerfile                    # Çok aşamalı imaj (JDK ile derle, JRE ile çalıştır)
├── docker-compose.yml            # Tek komutla çalıştırma (GEMINI_API_KEY, CVLENS_PORT)
├── AGENTS.md                     # Proje & AI ajanı kuralları
└── pom.xml
```

## ✅ Katkı Kuralı

`./mvnw test` yeşil geçmeden hiçbir değişiklik tamamlanmış sayılmaz. Ayrıntılar: [AGENTS.md](AGENTS.md).
