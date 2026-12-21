# 🔍 CVLens

[![CI](https://github.com/10sinan/cvlens/actions/workflows/ci.yml/badge.svg)](https://github.com/10sinan/cvlens/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-brightgreen)
![Build](https://img.shields.io/badge/build-Maven-blue)

**CVLens**, bir özgeçmişi (CV) bir iş ilanı metniyle karşılaştırarak **uyum yüzdesini** hesaplayan ve ilanda geçip CV'de bulunmayan **eksik anahtar kelimeleri** listeleyen bir web uygulamasıdır. Yapılan analizlerin geçmişi H2 veritabanında saklanır.

> 🚧 **Durum:** İlk aşama — proje iskeleti, `/health` endpoint'i ve CI kurulumu tamamlandı. İş mantığı ve veritabanı katmanı sonraki aşamalarda eklenecek.

---

## ✨ Planlanan Özellikler

- 📄 CV ve iş ilanı metnini web formu üzerinden yapıştırma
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
    C --> D[🌐 E2E Tests<br/>Selenium Headless Chrome]
    D --> E[🤖 AI Agent<br/>Kod inceleme / analiz]
    E --> F{main dalı mı?}
    F -- Evet --> G[🚢 Deploy]
    F -- Hayır --> H([PR durumu raporlanır])

    B -. başarısız .-> X([❌ Pipeline durur])
    C -. başarısız .-> X
    D -. başarısız .-> X
```

| Aşama              | Durum        | Açıklama                                              |
|--------------------|--------------|-------------------------------------------------------|
| Unit Tests         | ✅ Aktif     | `./mvnw test` — `.github/workflows/ci.yml`            |
| Integration Tests  | ⏳ Planlandı | Spring Boot Test + H2 ile katmanlar arası testler     |
| Selenium E2E       | ⏳ Planlandı | Headless Chrome ile uçtan uca kullanıcı senaryoları   |
| AI Agent           | ⏳ Planlandı | Değişikliklerin AI ajanı ile otomatik incelenmesi     |
| Deploy             | ⏳ Planlandı | Tüm aşamalar yeşilse `main` dalından otomatik dağıtım |

## 🛠️ Yerel Geliştirme

**Gereksinimler:** JDK 21 (Maven kurulu olması gerekmez, wrapper kullanılır).

```bash
# Testleri çalıştır
./mvnw test

# Uygulamayı başlat
./mvnw spring-boot:run
```

Uygulama ayağa kalktıktan sonra:

| Adres                                   | Açıklama               |
|-----------------------------------------|------------------------|
| http://localhost:8080/health            | Sağlık kontrolü (JSON) |
| http://localhost:8080/h2-console        | H2 veritabanı konsolu  |

```bash
curl http://localhost:8080/health
# {"status":"UP","application":"cvlens"}
```

## 📁 Proje Yapısı

```
cvlens/
├── .github/workflows/ci.yml      # GitHub Actions pipeline
├── src/main/java/com/cvlens/
│   ├── CvlensApplication.java    # Spring Boot giriş noktası
│   └── controller/               # HTTP katmanı (HealthController)
├── src/main/resources/
│   ├── application.properties
│   └── templates/                # Thymeleaf şablonları
├── src/test/java/com/cvlens/     # JUnit 5 testleri
├── AGENTS.md                     # Proje & AI ajanı kuralları
└── pom.xml
```

## ✅ Katkı Kuralı

`./mvnw test` yeşil geçmeden hiçbir değişiklik tamamlanmış sayılmaz. Ayrıntılar: [AGENTS.md](AGENTS.md).
