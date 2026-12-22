# 🔍 CVLens

[![CI](https://github.com/10sinan/cvlens/actions/workflows/ci.yml/badge.svg)](https://github.com/10sinan/cvlens/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-brightgreen)
![Build](https://img.shields.io/badge/build-Maven-blue)

**CVLens**, bir özgeçmişi (CV) bir iş ilanı metniyle karşılaştırarak **uyum yüzdesini** hesaplayan ve ilanda geçip CV'de bulunmayan **eksik anahtar kelimeleri** listeleyen bir web uygulamasıdır. Yapılan analizlerin geçmişi H2 veritabanında saklanır.

> ✅ **Durum:** Puanlama motoru, PDF CV yükleme, ilan linkinden metin çekme, H2 analiz geçmişi, Thymeleaf arayüzü ve unit / entegrasyon / Selenium E2E testleri hazır. Her PR Gemini ile otomatik incelenir. Sıradaki adım: deploy.

---

## ✨ Özellikler

- 📄 CV ve iş ilanı metnini web formu üzerinden yapıştırma
- 📎 CV'yi PDF olarak yükleme (Apache PDFBox ile metne çevrilir; en fazla 5MB, şifreli/taranmış PDF'lerde anlaşılır hata)
- 🔗 İlanı link olarak verme (sayfa metni Jsoup ile çekilir; çekilemezse anlaşılır hata gösterilir ve metin yapıştırılabilir)
- 📊 Anahtar kelime eşleşmesine dayalı uyum yüzdesi
- 🧩 Eksik anahtar kelimelerin listelenmesi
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
| Test          | JUnit 5, MockMvc, Selenium (Headless Chrome)|
| Build         | Maven (wrapper dahil)                       |
| CI/CD         | GitHub Actions                              |

## 🏛️ Mimari

```mermaid
flowchart LR
    U([Kullanıcı / Tarayıcı]) --> C[Controller<br/>Thymeleaf view & REST]
    C --> S[Service<br/>İş mantığı]
    S --> R[Repository<br/>Spring Data JPA]
    R --> DB[(H2 Veritabanı)]
```

Katmanlar tek yönlü bağımlıdır: `Controller -> Service -> Repository`. Ayrıntılı kurallar için [AGENTS.md](AGENTS.md) dosyasına bakın.

## 🚀 CI/CD Pipeline

```mermaid
flowchart LR
    A([Push / Pull Request]) --> B[🧪 Unit Tests<br/>JUnit 5]
    B --> C[🔗 Integration Tests<br/>Spring Boot Test + H2]
    C --> K[📊 Kapsam Kapısı<br/>JaCoCo, satır ≥ %80]
    K --> D[🌐 E2E Tests<br/>Selenium Headless Chrome]
    D --> E[🤖 AI Agent<br/>Kod inceleme / analiz]
    E --> F{main dalı mı?}
    F -- Evet --> G[🚢 Deploy]
    F -- Hayır --> H([PR durumu raporlanır])

    B -. başarısız .-> X([❌ Pipeline durur])
    C -. başarısız .-> X
    K -. %80 altı .-> X
    D -. başarısız .-> X
```

| Aşama              | Durum        | Açıklama                                              |
|--------------------|--------------|-------------------------------------------------------|
| Unit Tests         | ✅ Aktif     | `./mvnw test` — `.github/workflows/ci.yml`            |
| Integration Tests  | ✅ Aktif     | Spring Boot Test + H2 ile katmanlar arası testler (unit testlerle aynı iş) |
| Test Kapsamı       | ✅ Aktif     | JaCoCo; satır kapsamı %80'in altındaysa CI kırmızı. Rapor CI artifact'ı (`jacoco-coverage-report`) ve iş özeti olarak yayımlanır |
| Selenium E2E       | ✅ Aktif     | Ayrı CI işi, unit/integration geçtikten sonra çalışır. Testler Page Object yapısıyla yazılır (`e2e/pages/HomePage`); başarısız testin ekran görüntüsü ve sayfa kaynağı CI artifact'ı (`e2e-screenshots`) olarak yüklenir |
| AI Agent           | ✅ Aktif     | Gemini, her PR'ı AGENTS.md'ye göre inceleyip yorum bırakır (`ai-review.yml`) |
| Deploy             | ⏳ Planlandı | Tüm aşamalar yeşilse `main` dalından otomatik dağıtım |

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
./mvnw test -DexcludedGroups=e2e   # sadece unit + integration
./mvnw test -Dgroups=e2e -Djacoco.skip=true   # sadece Selenium E2E (kapsam kapısı olmadan)
```

**Test kapsamı (JaCoCo):** `./mvnw test` sonunda HTML rapor `target/site/jacoco/index.html` altında oluşur. Satır kapsamı %80'in altına düşerse build `BUILD FAILURE` ile kırılır. Eşik `pom.xml` içindeki `jacoco.minimum.line` özelliğindedir.

**AI inceleme kurulumu:** Repoya `GEMINI_API_KEY` adıyla bir Actions secret'ı ekleyin (ücretsiz anahtar: https://aistudio.google.com/apikey). Varsayılan model `gemini-flash-latest`; isterseniz `GEMINI_MODEL` repository variable'ı ile değiştirilebilir. Anahtar yoksa inceleme adımı atlanır, testler etkilenmez.

**İlan linki sınırları:** Yalnızca `http`/`https` HTML sayfaları; toplam 10 sn, en fazla 2MB ve 3 yönlendirme. Güvenlik için (SSRF) localhost ve iç ağ adresleri reddedilir. Giriş isteyen veya içeriği JavaScript ile yüklenen sitelerde (ör. LinkedIn) metin çekilemeyebilir; bu durumda ilan metnini yapıştırın. Testler gerçek internete çıkmaz, yerel bir sahte sunucu (`support/FakeJobSite`) kullanır.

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

## 📁 Proje Yapısı

```
cvlens/
├── .github/workflows/
│   ├── ci.yml                    # Testler: unit+integration → E2E
│   └── ai-review.yml             # Gemini ile otomatik PR incelemesi
├── src/main/java/com/cvlens/
│   ├── CvlensApplication.java    # Spring Boot giriş noktası
│   ├── controller/               # HTTP katmanı (Health, Analysis)
│   ├── service/                  # Puanlama iş mantığı
│   ├── repository/               # Spring Data JPA
│   └── model/                    # AnalysisRecord entity
├── src/main/resources/
│   ├── application.properties
│   └── templates/index.html      # Thymeleaf arayüzü
├── src/test/java/com/cvlens/
│   ├── service/                  # Unit testler
│   ├── integration/              # MockMvc + H2 entegrasyon testleri
│   └── e2e/                      # Selenium headless Chrome testleri
├── AGENTS.md                     # Proje & AI ajanı kuralları
└── pom.xml
```

## ✅ Katkı Kuralı

`./mvnw test` yeşil geçmeden hiçbir değişiklik tamamlanmış sayılmaz. Ayrıntılar: [AGENTS.md](AGENTS.md).
