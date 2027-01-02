![CVLens: CV ile iş ilanını karşılaştırır, uyum yüzdesini ve eksik becerileri gösterir](docs/images/kapak.svg)

<p align="center">
  <a href="https://github.com/10sinan/cvlens/actions/workflows/ci.yml"><img alt="CI" src="https://github.com/10sinan/cvlens/actions/workflows/ci.yml/badge.svg"></a>
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-orange">
  <img alt="Spring Boot 4.2" src="https://img.shields.io/badge/Spring%20Boot-4.2-brightgreen">
  <img alt="1035 test" src="https://img.shields.io/badge/test-1035-16211C">
  <img alt="Satır kapsamı %97,3" src="https://img.shields.io/badge/kapsam-%2597%2C3-16211C">
  <img alt="Mutasyon puanı %98,9" src="https://img.shields.io/badge/mutasyon-%2598%2C9-16211C">
</p>

**CVLens**, bir CV'yi iş ilanıyla karşılaştırır; uyum yüzdesini gösterir, eşleşen ve eksik becerileri metnin üzerinde işaretler. Kod her değiştiğinde testler, yapay zekâ test ajanı ve dağıtım CI'da kendiliğinden çalışır.

## 🗺️ Adım adım CVLens

![Kullanıcı giriş yapar, CV ve ilanı verir, sonucu görür. Kod değişince Unit, Integration, E2E ve AI Agent testleri sırayla çalışır; biri kırılırsa Deploy olmaz](docs/images/nasil-calisir.svg)

## 📸 Uygulama

![Analiz sonucu: CV ve ilan yan yana, %69 uyum; eşleşen beceriler sarıyla çizili, eksikler kırmızıyla halkalı](docs/images/02-analiz-sonucu.png)

Eşleşen beceriler iki metinde de sarıyla çizilir, eksikler ilanda kırmızıyla halkalanır. Ortadaki bir kelimenin üstüne gelince metinlerdeki yeri öne çıkar.

| Boş form | Anlaşılır hata mesajı |
|---|---|
| ![Boş analiz formu](docs/images/01-ana-sayfa.png) | ![Hata mesajı gösterilen form](docs/images/03-hata-mesaji.png) |

| Aday: başvurusunu izler | İK: başvuruyu değerlendirir |
|---|---|
| ![Başvurularım sayfası: üç başvuru, uyum puanı, durum ve geçmiş](docs/images/10-basvurularim.png) | ![İK sayfası: adayların puanı, durumu ve notlar](docs/images/11-ik-basvurular.png) |

| Giriş | Açık ilanlar |
|---|---|
| ![Giriş sayfası](docs/images/09-giris.png) | ![Açık ilanlar: zorunlu ve tercih edilen beceriler](docs/images/13-ilanlar.png) |

## 🔐 Giriş ve roller

Uygulama giriş ister; kayıt olan herkes **aday** olur ve yalnızca kendi geçmişini görür. **İK** ve **yönetici** rollerini yönetici, Kullanıcılar sayfasından atar.

| Rol | Yapabildikleri |
|---|---|
| Aday | CV kaydeder, açık ilanlara başvurur, başvurusunun durumunu izler |
| İK | Şirketini ekler, ilan yayımlar, başvuruları puana göre sıralı görür, durum ve not ekler |
| Yönetici | Rolleri atar, işlem kayıtlarını görür, demo verileri ekler |

Veritabanında 16 tablo vardır.

Her rol için bir deneme hesabı (`aday@`, `ik@`, `admin@cvlens.local`) açmak için uygulamayı en az 8 karakterlik `CVLENS_DEMO_PASSWORD` ile başlat.

### Gösterim için demo verileri

Boş ekran göstermemek için yönetici hesabıyla gir, **Kullanıcılar** sayfasının altındaki **Demo verileri ekle** butonuna bas. İki şirket, dört ilan, CV'ler, farklı durumlarda başvurular ve geçmiş analizler eklenir; sonra `aday@` ve `ik@` hesaplarıyla dolu ekranları gezebilirsin.

![Kullanıcılar sayfası: demo verileri eklendi](docs/images/12-demo-verileri.png)

- Kişiler ve şirketler uydurmadır, puanlar gerçekten hesaplanır. Uydurma kişilerin hesaplarına girilemez.
- Veriler bir kez eklenir ve var olan kayıtlara dokunmaz. H2 bellek içi olduğu için uygulama yeniden başlayınca silinir.

## ✨ Nasıl çalışır?

```mermaid
flowchart LR
    CV[📄 CV<br/>metin veya PDF] --> K{Becerileri<br/>karşılaştır}
    IL[📋 İş ilanı<br/>metin veya link] --> K
    K --> P[📊 Uyum yüzdesi<br/>%80 zorunlu + %20 tercih]
    K --> E[🧩 Eksik beceriler]
    K -. istenirse .-> G[🤖 Gemini puanı<br/>ve öneriler]
    P --> H[(🗂️ Geçmiş)]
    E --> H
    G -.-> H
```

"Arıyoruz", "dinamik" gibi sıradan kelimeler puanı etkilemez. PostgreSQL bilen adayın SQL de bildiği varsayılır. Beceri listesi [`skills.txt`](src/main/resources/skills.txt) dosyasındadır.

## 🚀 CI/CD zinciri

```mermaid
flowchart LR
    A([Commit]) --> B[🧪 Unit]
    B --> C[🔗 Integration<br/>kapsam ≥ %80]
    C --> D[🌐 E2E<br/>Selenium]
    D --> E[🤖 AI Agent]
    E --> G[🚢 Deploy<br/>yalnızca main]
    B --> M[🧬 Mutasyon<br/>puan ≥ %95]
    C --> DK[🐳 Docker<br/>duman testi]
    M --> G
    DK --> G
```

**Bir aşama kırılırsa ona bağlı sonraki aşamalar ve Deploy çalışmaz.**

`main`'deki ilk başarılı dağıtım ([koşuyu gör](https://github.com/10sinan/cvlens/actions/runs/52721708356)):

![GitHub Actions: Unit, Integration, E2E, AI Agent ve Deploy işlerinin hepsi yeşil](docs/images/07-ci-zinciri.png)

<details>
<summary><b>Aşamaların ayrıntıları</b></summary>

| Aşama              | Durum        | Açıklama                                              |
|--------------------|--------------|-------------------------------------------------------|
| Unit Tests         | ✅ Aktif     | Ayrı CI işi, zincirin ilk halkası (`.github/workflows/ci.yml`) |
| Integration Tests  | ✅ Aktif     | Spring Boot Test + H2 ile katmanlar arası testler; unit testlerden sonra çalışan ayrı CI işi (`@Tag("integration")`) |
| Test Kapsamı       | ✅ Aktif     | JaCoCo; unit ve entegrasyon testlerinin toplam kapsamı entegrasyon işinde ölçülür, satır kapsamı %80'in altındaysa CI kırmızı. Rapor CI artifact'ı (`jacoco-coverage-report`) ve iş özeti olarak yayımlanır |
| Mutasyon Testi     | ✅ Aktif     | PIT, `service` paketindeki koda mutant ekler; mutasyon puanı %95'in altındaysa CI kırmızı. Rapor CI artifact'ı (`pit-mutation-report`) ve iş özeti olarak yayımlanır |
| Selenium E2E       | ✅ Aktif     | Ayrı CI işi, entegrasyon testleri geçtikten sonra çalışır. Testler Page Object yapısıyla yazılır (`e2e/pages/HomePage`); başarısız testin ekran görüntüsü ve sayfa kaynağı CI artifact'ı (`e2e-screenshots`) olarak yüklenir |
| Docker             | ✅ Aktif     | Ayrı CI işi (entegrasyondan sonra, E2E ile paralel): imaj `docker compose` ile derlenip başlatılır, HEALTHCHECK beklenir, `scripts/docker-smoke-test.sh` `/health`, ana sayfa, örnek bir analiz ve analiz saatini doğrular |
| AI Agent Testi     | ✅ Aktif     | Ayrı CI işi, E2E'den sonra çalışır: Gemini gereksinimlerden senaryo üretir, ajan bunları tarayıcıda dener, sonuçları ve logları yorumlatıp rapor yazar (iş özeti ve `ai-agent-report` artifact'ı) |
| AI Kod İncelemesi  | ✅ Aktif     | Gemini, her PR'ı AGENTS.md'ye göre inceleyip yorum bırakır (`ai-review.yml`); PR'ı engellemez |
| Deploy             | ✅ Aktif     | Yalnızca `main`'de ve tüm aşamalar yeşilse: imaj GitHub Container Registry'ye yüklenir, indirilip geçici test ortamında başlatılır, `/health` ve duman testiyle doğrulanır (`scripts/deploy.sh`). `latest` etiketini ancak doğrulanan imaj alır |

</details>

## 🤖 Yapay zekâ test ajanı

```mermaid
flowchart LR
    R[📋 Gereksinimler<br/>+ mevcut testler] --> P[Gemini<br/>senaryo üretir]
    P --> S[Selenium<br/>tarayıcıda dener]
    S --> V{Kural ihlali<br/>var mı?}
    S --> Y[Gemini sonuçları<br/>ve logları yorumlar]
    V -- Evet --> X([❌ CI durur])
    V -- Hayır --> OK([✅ Deploy'a geçer])
    Y --> RP[📝 Türkçe rapor]
```

Ajan ilk CI koşusunda gerçek bir hata buldu: anlamsız bir CV hata yerine %0 puan alıyordu (S5). Hata sonra düzeltildi. [Koşuyu gör](https://github.com/10sinan/cvlens/actions/runs/52717538209)

![AI Agent raporu: Gemini'nin ürettiği 7 senaryo, S5 şüpheli](docs/images/06-ai-agent-raporu.png)

CI'ı modelin görüşü değil, kodla denetlenen kurallar durdurur. Gemini'ye ulaşılamazsa depodaki yedek senaryolar çalışır ve rapor bunu yazar.

## 🧪 Test sonuçları

| 🧪 Birim | 🔗 Entegrasyon ve veri | 🌐 Selenium E2E | 🤖 AI Agent | Toplam |
|:---:|:---:|:---:|:---:|:---:|
| **939** | **72** | **23** | **1** | **1035** |

**Kapsam (JaCoCo): satır %97,3, dal %97,7**

![JaCoCo kapsam raporu](docs/images/04-jacoco-kapsam.png)

**Mutasyon testi (PIT): 377 hatanın 373'ü yakalandı (%98,9)**

![PIT mutasyon raporu](docs/images/05-pit-mutasyon.png)

Test stratejisi, gereksinim → test eşlemesi, bulunan hatalar ve sınırlamalar: **[Doğrulama ve Geçerleme belgesi](docs/DOGRULAMA-GECERLEME.md)**

## ▶️ Çalıştır

```bash
docker run --rm -p 8090:8080 ghcr.io/10sinan/cvlens:latest   # hazır imajla (yalnızca Docker gerekir)
docker compose up --build -d                                 # kaynaktan derleyerek
./mvnw spring-boot:run                                       # JDK 21 ile
```

Sonra http://localhost:8090 adresini aç. Gemini değerlendirmesi için `docker compose` veya `./mvnw` komutunun başına `GEMINI_API_KEY=anahtarın`, `docker run` komutuna `-e GEMINI_API_KEY=anahtarın` ekle ([ücretsiz anahtar](https://aistudio.google.com/apikey)).

<details>
<summary><b>Docker ayrıntıları</b></summary>

```bash
CVLENS_PORT=18080 docker compose up --build -d        # 8090 doluysa başka port
scripts/docker-smoke-test.sh http://localhost:8090    # duman testi
docker compose down                                   # durdur
```

- `Dockerfile` iki aşamalıdır: `eclipse-temurin:21-jdk` içinde `./mvnw package` ile jar üretilir, `eclipse-temurin:21-jre` tabanlı küçük imajda root olmayan `cvlens` kullanıcısıyla çalışır. Jar Spring Boot katmanlarına ayrılır; kod değişince sadece küçük uygulama katmanı yeniden oluşur.
- İmaj derlenirken testler çalıştırılmaz (`-DskipTests`): testler CI'da imajdan önceki işlerde koşar, E2E için gereken Chrome da imajda yoktur. CI'daki Docker işi de ancak entegrasyon testleri geçtikten sonra çalışır.
- `GEMINI_API_KEY` imaja gömülmez, sadece çalışma anında ortam değişkeni olarak verilir.
- Sağlık durumu `HEALTHCHECK` ile `/health` üzerinden izlenir (`docker compose ps` → `healthy`).
- H2 bellek içidir: konteyner yeniden oluşturulunca analiz geçmişi silinir. `/h2-console` güvenlik gereği konteyner dışından gelen bağlantıları reddeder (H2'nin `webAllowOthers` varsayılanı kapalı).

| Adres | Açıklama |
|---|---|
| http://localhost:8090/ | Analiz formu ve geçmiş |
| http://localhost:8090/health | Sağlık kontrolü (JSON) |
| http://localhost:8090/h2-console | H2 konsolu (yalnızca Docker'sız çalışırken) |

</details>

<details>
<summary><b>Testleri çalıştırma ve CI kurulumu</b></summary>

`./mvnw test` tüm testleri çalıştırır. E2E testleri için Chrome gerekir; yoksa yerelde atlanır, CI'da hata verir.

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

</details>

<details>
<summary><b>İlan linki, Gemini ve gizlilik sınırları</b></summary>

**İlan linki sınırları:** Yalnızca `http`/`https` HTML sayfaları; toplam 10 sn, en fazla 2MB ve 3 yönlendirme. Güvenlik için (SSRF) localhost ve iç ağ adresleri reddedilir. Giriş isteyen veya içeriği JavaScript ile yüklenen sitelerde (ör. LinkedIn) metin çekilemeyebilir; bu durumda ilan metnini yapıştırın. Testler gerçek internete çıkmaz, yerel bir sahte sunucu (`support/FakeJobSite`) kullanır.

**Gemini değerlendirmesi:** Uygulamayı ücretsiz bir anahtarla başlatın ve formda "Yapay zekâ ile değerlendir" kutusunu işaretleyin:

```bash
GEMINI_API_KEY=anahtariniz ./mvnw spring-boot:run
```

- Anahtar yoksa, kota dolduysa veya Gemini 30 sn içinde yanıt vermezse analiz yine tamamlanır; kelime puanı ve nedeni gösterilir. Ana modelin (`gemini-flash-latest`) kotası dolduğunda, model yoğun olduğunda veya 20 sn içinde yanıt vermediğinde `gemini-flash-lite-latest` denenir. Ayarlar `application.properties` içinde `cvlens.gemini.*` altındadır.
- **Gizlilik:** Gemini'nin ücretsiz katman şartları kişisel bilgi gönderilmemesini ister ve gönderilen metinler Google tarafından incelenebilir. Bu yüzden metinler yalnızca kutu işaretlenirse gönderilir; e-posta, telefon, kimlik numarası, http/www linkleri ve bilinen profil linkleri (LinkedIn, GitHub vb.) önce gizlenir. İsim, adres ve `ayse.dev` gibi yalın site adresleri otomatik gizlenmez.
- Testler gerçek Gemini'ye bağlanmaz, yerel bir sahte sunucu (`support/FakeGemini`) kullanır.

</details>

## 🏛️ Mimari

```mermaid
flowchart LR
    U([Tarayıcı]) --> C[Controller<br/>Thymeleaf]
    C --> S[Service<br/>iş mantığı]
    S -. isteğe bağlı .-> G[(Gemini API)]
    S --> R[Repository<br/>Spring Data JPA]
    R --> DB[(H2)]
```

<details>
<summary><b>Teknoloji yığını</b></summary>

| Katman        | Teknoloji                                   |
|---------------|---------------------------------------------|
| Dil           | Java 21                                     |
| Framework     | Spring Boot (Web MVC)                       |
| Arayüz        | Thymeleaf                                   |
| Veri          | Spring Data JPA + H2                        |
| Giriş ve yetki | Spring Security                            |
| PDF           | Apache PDFBox 3                             |
| İlan linki    | Jsoup                                       |
| Yapay zekâ    | Google Gemini API (JDK `HttpClient` ile)    |
| Test          | JUnit 5, MockMvc, Selenium (Headless Chrome)|
| Test kalitesi | JaCoCo (kapsam), PIT (mutasyon testi)       |
| Build         | Maven (wrapper dahil)                       |
| Konteyner     | Docker (çok aşamalı imaj) + Docker Compose  |
| CI/CD         | GitHub Actions                              |

</details>

<details>
<summary><b>Proje yapısı</b></summary>

```
cvlens/
├── .github/workflows/
│   ├── ci.yml                    # Testler: unit → integration → E2E → AI Agent → deploy; mutasyon ve Docker
│   └── ai-review.yml             # Gemini ile otomatik PR incelemesi
├── src/main/java/com/cvlens/
│   ├── CvlensApplication.java    # Spring Boot giriş noktası
│   ├── controller/               # HTTP katmanı (analiz, hesap, aday, İK, yönetici)
│   ├── config/                   # Giriş ve yetki kuralları, deneme hesapları
│   ├── service/                  # İş mantığı (puanlama, PDF, ilan linki, Gemini, ilan, başvuru, demo verileri)
│   ├── repository/               # Spring Data JPA
│   └── model/                    # JPA entity'leri (16 tablo)
├── src/main/resources/
│   ├── application.properties
│   ├── skills.txt                # Puanlamada tanınan bilişim becerileri
│   ├── static/css/               # Stil, font (Michroma, SIL OFL) ve betikler; giriş yapmadan açılan tek statik klasör
│   └── templates/                # Thymeleaf sayfaları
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
├── scripts/fetch-maven.sh       # Maven'ı indirir, ağ hatasında yeniden dener
├── scripts/deploy.sh             # Yayınlanan imajı indirip başlatır ve doğrular
├── Dockerfile                    # Çok aşamalı imaj (JDK ile derle, JRE ile çalıştır)
├── docker-compose.yml            # Tek komutla çalıştırma (GEMINI_API_KEY, CVLENS_PORT)
├── AGENTS.md                     # Proje & AI ajanı kuralları
└── pom.xml
```

</details>

Katkı kuralı: `./mvnw test` yeşil geçmeden hiçbir değişiklik tamamlanmış sayılmaz. Ayrıntılar: [AGENTS.md](AGENTS.md).
