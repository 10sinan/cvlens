# AGENTS.md — CVLens Proje Kuralları

Bu dosya, bu repoda çalışan tüm geliştiriciler ve AI ajanları (Claude Code, Codex vb.) için bağlayıcı kurallardır.

## Proje Özeti

CVLens; bir özgeçmiş (CV) metnini bir iş ilanı metniyle karşılaştırıp ilandaki bilişim becerilerine (`src/main/resources/skills.txt`) göre **uyum yüzdesini** ve **eksik anahtar kelimeleri** hesaplayan, analiz geçmişini **H2** veritabanında saklayan bir Spring Boot web uygulamasıdır.

## Teknoloji Yığını

| Alan            | Teknoloji                                  |
|-----------------|--------------------------------------------|
| Dil             | Java 21                                    |
| Framework       | Spring Boot (Spring Web MVC)               |
| Build           | Maven (her zaman `./mvnw` wrapper'ı ile)   |
| Arayüz          | Thymeleaf                                  |
| Veri erişimi    | Spring Data JPA                            |
| Veritabanı      | H2 (in-memory)                             |
| Giriş ve yetki  | Spring Security (`config/SecurityConfig`)  |
| PDF okuma       | Apache PDFBox 3 (`PdfTextExtractor`)       |
| İlan linki okuma | Jsoup (`JobPostingFetcher`)               |
| Yapay zekâ      | Gemini API, JDK `HttpClient` (`GeminiReviewer`) |
| Birim/entegrasyon testi | JUnit 5, Spring Boot Test, MockMvc |
| E2E testi       | Selenium WebDriver + Headless Chrome       |
| Mutasyon testi  | PIT (`pitest-maven`), `service` paketi, eşik %95 |
| Konteyner       | Docker (çok aşamalı `Dockerfile`) + Docker Compose |
| CI/CD           | GitHub Actions                             |

Yeni bir bağımlılık eklemeden önce gerçekten gerekli olduğundan emin ol; yığının dışına çıkan seçimleri (ör. başka bir veritabanı, başka bir template motoru) gerekçesiyle belirtmeden yapma.

## Mimari: Katmanlı Yapı

İstek akışı her zaman tek yönlüdür:

```
Controller  ->  Service  ->  Repository  ->  (H2)
```

- **Controller** (`com.cvlens.controller`): Sadece HTTP isteğini alır, doğrular, Service'i çağırır, view/JSON döner. İş mantığı içermez. Repository'ye doğrudan erişmez.
- **Service** (`com.cvlens.service`): Tüm iş mantığı burada (uyum yüzdesi, anahtar kelime çıkarımı vb.). Saf ve test edilebilir tutulur.
- **Repository** (`com.cvlens.repository`): Spring Data JPA arayüzleri. Sadece veri erişimi.
- **Model/Entity** (`com.cvlens.model`): JPA entity'leri ve DTO'lar.

Kurallar:
- Katman atlamak yasaktır (Controller -> Repository gibi).
- Bağımlılıklar constructor injection ile verilir (`@Autowired` alan enjeksiyonu kullanma).
- Thymeleaf şablonları `src/main/resources/templates/` altında durur.

## Test Kuralları

- Her yeni iş mantığı için Service katmanında birim testi yazılır.
- Controller'lar MockMvc ile, veri katmanı `@DataJpaTest` ile test edilir. E2E dışında Spring bağlamı açan her test `@Tag("integration")` alır (E2E testleri `AbstractE2ETest`'ten `e2e` etiketini alır); CI unit ve integration işlerini buna göre ayırır.
- Selenium E2E testleri Headless Chrome ile çalışır ve CI'da ayrı bir aşamadır.
- Testler gerçek internete çıkmaz (tek istisna: `AI_AGENT=true` ile çalışan `agent/AiAgentTest`); dış siteler yerel sahte sunucu (`support/FakeJobSite`), Gemini ise `support/FakeGemini` ile taklit edilir.
- Yapay zekâ test ajanında (`agent/`) CI'ı yalnızca `Invariants` kuralları durdurur; modelin görüşü tek başına testi kırmaz.
- Test sınıfları, test ettikleri sınıfla aynı paket yapısında `src/test/java` altında yer alır.
- Mutasyon testi (PIT) `service` paketini ölçer ve CI'da ayrı bir aşamadır; mutasyon puanı %95'in altına düşerse CI kırmızı olur. Hayatta kalan bir mutant için önce davranışı doğrulayan bir test yaz; eşdeğer (davranışı değiştirmeyen) mutantlar için kodu puana göre şekillendirme.

## ✅ Tamamlanma Tanımı (Definition of Done)

> **`./mvnw test` başarıyla (yeşil) geçmeden hiçbir görev bitmiş sayılmaz.**

- Görevi bitirdiğini bildirmeden önce `./mvnw test` komutunu çalıştır ve `BUILD SUCCESS` çıktısını gör.
- Kırmızı test varken commit/PR açma; testi atlamak (`@Disabled`, `-DskipTests`) çözüm değildir.
- Var olan bir testi geçirmek için silme veya zayıflatma.

## Commit ve PR Kuralları

Dal adları, commit mesajları, PR başlıkları ve PR açıklamaları **İngilizce** yazılır.

| Ne | Biçim | Örnek |
|---|---|---|
| Dal adı | `type/short-name` | `feat/pdf-cv-upload` |
| Commit mesajı | `type: summary` | `fix: reject out-of-range ports` |
| PR başlığı | `type: summary` | `feat: upload CV as PDF` |
| PR açıklaması | `## What changed` ve `## Verification` bölümleri | |

- Türler: `feat` (yeni özellik), `fix` (hata düzeltme), `test`, `docs`, `ci`.
- Özet küçük harfle ve emir kipinde başlar, sonunda nokta olmaz. Gerekirse gövdede değişikliğin nedeni yazılır.
- `main`'e doğrudan push yapılmaz; her değişiklik PR ile ve CI yeşilken birleşir.
- Bu kurallar yeni commit ve PR'lar içindir; eski geçmiş yeniden yazılmaz.

## Sık Kullanılan Komutlar

```bash
./mvnw test              # tüm testler
./mvnw spring-boot:run   # uygulamayı http://localhost:8090 adresinde başlat
./mvnw package           # çalıştırılabilir jar üret (target/)
./mvnw test-compile pitest:mutationCoverage -Djacoco.skip=true   # mutasyon testi, rapor: target/pit-reports/index.html
docker compose up --build -d                 # Docker ile başlat (GEMINI_API_KEY isteğe bağlı)
scripts/docker-smoke-test.sh http://localhost:8090   # konteynere duman testi
```

Not: Derleme için **JDK 21** gerekir. Sistemde sadece JRE varsa `JAVA_HOME` bir JDK 21'i göstermelidir.
