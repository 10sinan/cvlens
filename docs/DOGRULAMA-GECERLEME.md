# CVLens: Doğrulama ve Geçerleme (V&V) Belgesi

Bu belge CVLens'in nasıl test edildiğini, hangi gereksinimin hangi testle güvence altına alındığını ve ölçülen kalite sonuçlarını özetler.

- **Doğrulama (verification): "Ürünü doğru mu yapıyoruz?"** Kodun tasarıma ve kurallara uyduğu otomatik testler, kapsam ve mutasyon ölçümleri, CI kapıları ve kod incelemesiyle kontrol edilir.
- **Geçerleme (validation): "Doğru ürünü mü yapıyoruz?"** Uygulamanın kullanıcının asıl ihtiyacını (CV'nin bir ilana ne kadar uyduğunu görmek) karşıladığı, kullanıcı gözünden yazılmış E2E senaryoları, gerçek Docker imajı üzerinde duman testi ve örnek verilerle elle deneme ile kontrol edilir.

> Sayılar ve ekran görüntüleri 2 Ocak 2027 tarihlidir (gerçek Gemini denemesi 31 Aralık 2026). CI her PR'da ve `main`'e her birleştirmede aynı ölçümleri yeniden üretir.

---

## 1. Özet

| Ölçüt | Sonuç | CI kapısı |
|---|---|---|
| Otomatik test sayısı | **1035** (939 birim, 4 veri katmanı, 68 entegrasyon, 23 E2E, 1 AI Agent). 314 birim testi, listedeki her beceriyi tek tek dener | Tek bir test bile kırmızıysa CI durur |
| Satır kapsamı (JaCoCo) | **%97,3** (1039/1068 satır) | %80 altı → kırmızı |
| Dal kapsamı (JaCoCo) | **%97,7** (342/350 dal) | Raporlanır |
| Mutasyon puanı (PIT, `service` paketi) | **%98,9** (377 mutantın 373'ü) | %95 altı → kırmızı |
| Docker imajı duman testi | `/health`, ana sayfa, örnek analiz (%50) ve analiz saati (Türkiye) | Başarısızsa kırmızı |
| AI kod incelemesi (Gemini) | Her PR'a yorum | Bilgilendirme amaçlı, PR'ı engellemez |

Kapsam unit + entegrasyon testleriyle ölçülür (CI'da iki ayrı işin kapsamı birleştirilir; yerelde `./mvnw test -DexcludedGroups=e2e` aynı sonucu verir). Mutasyon puanı yalnızca iş mantığının bulunduğu `com.cvlens.service` paketinde ölçülür.

---

## 2. Gereksinimler

### Fonksiyonel gereksinimler

| No | Gereksinim |
|---|---|
| **G1** | Kullanıcı CV ve ilan metnini yapıştırınca, ilandaki **bilişim becerilerinin** CV'de bulunma oranı **uyum yüzdesi** olarak gösterilir. Zorunlu beceriler puanın **%80**'ini, tercih edilenler **%20**'sini belirler; ilanda yalnız biri varsa o %100 sayılır. "Arıyoruz", "dinamik" gibi sıradan kelimeler puanı etkilemez. İlanda 3'ten az beceri tanınırsa genel kelimeler karşılaştırılır ve bu, sonuçta bir notla belirtilir. |
| **G2** | Eşleşen ve **eksik anahtar kelimeler** (beceriler) ayrı ayrı listelenir. Farklı yazımlar tek beceri sayılır (Postgres = PostgreSQL, k8s = Kubernetes, Java17 = Java, mikroservise = mikroservis). Bir beceriyi bilen adayın **mutlaka bildiği** beceriler de var sayılır (PostgreSQL → SQL, Spring Boot → Spring → Java); ilanın istedikleri bundan etkilenmez. Genel kelime karşılaştırmasında kelimeler küçük harfe çevrilir (Türkçe `İ` dahil), noktalama, stop-word ve tek harfli kelimeler atılır. |
| **G3** | Boş veya anlamsız girdide anlaşılır bir hata gösterilir ve hiçbir kayıt yapılmaz. |
| **G4** | Her analiz H2 veritabanına kaydedilir; **geçmiş**, en yenisi üstte olacak şekilde listelenir. |
| **G5** | CV **PDF olarak yüklenebilir**; metne çevrilir (Türkçe karakterler korunur). PDF seçilirse yapıştırılan metin yerine o kullanılır. |
| **G6** | Bozuk, şifreli, metinsiz veya 5MB'tan büyük PDF'de anlaşılır hata verilir; girilen diğer bilgiler kaybolmaz. |
| **G7** | İlan **link olarak** verilebilir; sayfanın okunabilir metni çekilir (menü, script, footer atılır; karakter seti ve yönlendirmeler doğru işlenir). Link, yapıştırılan metne göre önceliklidir. |
| **G8** | Link çekilemezse (HTTP hatası, zaman aşımı, HTML olmayan içerik, geçersiz link) nedenini açıklayan bir hata gösterilir ve kullanıcı metni yapıştırarak devam edebilir. |
| **G9** | Kullanıcı onay kutusunu işaretlerse **Gemini** uygunluk puanı ve CV iyileştirme önerileri üretilir, kelime puanının yanında gösterilir ve kaydedilir. |
| **G10** | Gemini anahtarı yoksa, kota dolduysa, model yanıt vermezse veya yanıt bozuksa analiz yine tamamlanır: **kelime puanına düşülür** ve neden gösterilir. Ana model başarısız olursa yedek model denenir. |
| **G11** | Uygulama **giriş ister**; ziyaretçi e-posta ve şifreyle kayıt olabilir. Her kullanıcı yalnızca **kendi geçmişini** görür. |
| **G12** | Üç rol vardır: aday, İK, yönetici. Kayıt olan herkes adaydır; rolleri yalnızca **yönetici** değiştirir. Yetkisiz istek reddedilir (403). |
| **G13** | **İK** bir şirket ekler, ilan yayımlar ve kapatır. İlanın zorunlu ve tercih edilen becerileri metinden çıkarılıp gösterilir. Kapalı ilan listelenmez. |
| **G14** | **Aday** CV'lerini kaydeder, açık ilana bir kez başvurur; uyum puanı o anda hesaplanır. Başvurusunun durumunu ve geçmişini görür. Başvuruda kullanılan CV silinemez. |
| **G15** | İK yalnızca **kendi ilanlarına** gelen başvuruları puana göre sıralı görür, durumunu değiştirir ve adayın görmediği notlar ekler. Yönetici önemli işlemlerin kaydını görür. |
| **G16** | Yönetici tek butonla **demo verileri** ekler: uydurma şirket, ilan, CV, başvuru ve analizler. Puanlar gerçekten hesaplanır; veriler bir kez eklenir, var olan kayıtlar değişmez. |

### Fonksiyonel olmayan gereksinimler

| No | Gereksinim |
|---|---|
| **N1 Güvenlik (SSRF)** | Kullanıcının verdiği link ile sunucu iç ağa (localhost, 10.x, 169.254.x, 100.64.x, IPv6 özel ağ vb.) istek atmaya zorlanamaz. Kontrol her yönlendirmede ve alan adının tüm IP'leri için tekrarlanır. |
| **N2 Gizlilik** | Onay kutusu işaretlenmedikçe Gemini'ye hiçbir şey gönderilmez. Gönderilirken e-posta, telefon, kimlik numarası ve profil linkleri gizlenir. API anahtarı loglara ve ekrana yazılmaz, imaja gömülmez. |
| **N3 Yanıt süresi** | İlan linki toplam 10 sn, Gemini toplam 30 sn ile sınırlıdır (ana model en fazla sürenin 2/3'ü). Yarım kalan yanıtlar da kesilir. |
| **N4 Kaynak sınırları** | PDF en fazla 5MB, ilan sayfası en fazla 2MB, en fazla 3 yönlendirme. Sınırın tam üstü/altı doğru ele alınır. |
| **N5 Çalıştırılabilirlik** | Uygulama Docker ile tek komutla ayağa kalkar ve `/health` ile sağlığını bildirir. |
| **N6 Test yalıtımı** | Testler gerçek internete çıkmaz; dış siteler ve Gemini yerel sahte sunucularla taklit edilir. Tek istisna, yalnızca `AI_AGENT=true` iken çalışan yapay zekâ test ajanıdır. |

---

## 3. Test stratejisi

### 3.1 Test seviyeleri

| Seviye | Araç | Ne doğrular | Sayı |
|---|---|---|---|
| Birim | JUnit 5, AssertJ, Mockito | `service` paketindeki iş mantığı (885) ve test ajanının kendi mantığı (46), tek başına ve hızlı | 931 |
| Veri katmanı | `@DataJpaTest` + H2 | Repository sorgusu, kayıt/geri okuma, sıralama, kullanıcıya göre ayrım | 4 |
| Entegrasyon | `@SpringBootTest` + MockMvc + H2 | Controller → Service → Repository akışı, HTTP durum kodları, hata sayfaları, işlem (transaction) davranışı, roller ve yetkiler | 58 |
| E2E (uçtan uca) | Selenium WebDriver + Headless Chrome, Page Object | Gerçek tarayıcıda kullanıcı senaryoları | 22 |
| AI Agent | Gemini + Selenium | Gemini'nin gereksinimlerden ürettiği senaryolarda uygulamanın kurallara uyduğu (bkz. 3.3) | 1 test, koşu başına 3-8 senaryo |
| Duman testi | `scripts/docker-smoke-test.sh` | Üretim imajının çalıştığı ve temel akışın işlediği | CI'da her PR |
| Mutasyon | PIT | Testlerin hataları gerçekten yakalayıp yakalamadığı | 354 mutant |

Test piramidi gözetildi: hızlı birim testleri çoğunlukta, yavaş E2E testleri yalnızca ana kullanıcı senaryolarında.

### 3.2 Kullanılan test teknikleri

- **Eşdeğerlik sınıfları:** HTTP hataları sınıflara ayrıldı ("izin vermiyor": 401/403/429/999, "bulunamadı": 404/410, "hata döndürdü": 300/500/503). IP adresleri de genel, özel, loopback, link-local, CGNAT, çoklu yayın ve ayrılmış sınıflara ayrıldı; her sınıftan örnek denendi.
- **Sınır değer analizi:**
  - Sayfa boyutu tam 2MB kabul, 1 bayt fazlası red.
  - 3 yönlendirme kabul, 4'ü red.
  - Puan sınırları 0 ve 100.
  - Port 65535 geçerli, 99999 geçersiz.
  - `100.63.255.255` genel, `100.64.0.1` ile `100.127.255.255` iç ağ, `100.128.0.1` genel; `240.0.0.1` ayrılmış.
  - Gemini'de "yavaş ama süresinde" yanıt veren ana model kullanılıyor.
- **Parametrik testler:** `@ParameterizedTest` ile tek senaryo birçok girdiyle koşuldu (ör. 30 farklı kişisel bilgi biçimi, 19 bozuk Gemini yanıtı, 16 iç ağ adresi).
- **Test dublörleri:**
  - Mockito (repository, `GeminiReviewer`).
  - `support/FakeJobSite`: yavaş yanıt, yarım gövde, yönlendirme ve HTTP hatası üretebilen sahte ilan sitesi.
  - `support/FakeGemini`: kota, yoğunluk, takılma ve bozuk yanıt üretebilen sahte Gemini.
  - Sahte DNS çözümleyici.
- **Hata enjeksiyonu:** Ağ kopması, zaman aşımı, yarım kalan yanıt, kesilen (interrupt) istek ve geçersiz API anahtarı bilerek üretilip uygulamanın düzgün düştüğü doğrulandı.
- **Page Object (E2E):** Sayfa ayrıntıları `e2e/pages/HomePage` içinde. Testler kullanıcı dilinde okunur, arayüz değişince tek yer güncellenir.
- **Kapsam ve mutasyon analizi:** JaCoCo hangi satırların çalıştığını, PIT ise testlerin hatayı gerçekten fark edip etmediğini ölçer (bkz. bölüm 5).
- **Statik inceleme:** Her PR'ı Gemini, AGENTS.md kurallarına göre inceleyip yorum bırakır.

### 3.3 Yapay zekâ test ajanı

`src/test/java/com/cvlens/agent` altındaki ajan CI'da E2E testlerinden sonra çalışır:

1. **Planlar:** Bu belgedeki G1-G16 tablosunu ve var olan E2E testlerinin adlarını Gemini'ye verir. Gemini eksik gördüğü durumları ve denenecek senaryoları yazar.
2. **Çalıştırır:** Senaryoları headless Chrome ile çalışan uygulamada dener. Model yalnızca CV metni, ilan metni ve yapay zekâ kutusunu seçebilir; adres veya komut veremez. Geçersiz senaryolar atlanır. PDF ve link senaryoları kapsam dışıdır, onları E2E testleri dener.
3. **Yorumlar:** Görülenleri ve uygulamanın WARN/ERROR loglarını Gemini'ye verip olası nedenleri yazdırır.
4. **Raporlar:** Türkçe rapor iş özetine ve `ai-agent-report` artifact'ına yazılır.

**Karar modele bırakılmaz.** Model aynı girdiye farklı yanıt verebilir ve beklentisi yanlış olabilir. CI'ı yalnızca kodla denetlenen kurallar (`Invariants`) durdurur: sayfa çökmez; boş veya yalnızca noktalama/simge içeren girdi hata verir; sonuç geçmişe tam bir kayıt, hata sıfır kayıt ekler; puan 0-100 arasındadır ve listelerle çelişmez; bir beceri iki listede birden olmaz; Gemini'ye ulaşılamadığı kullanıcıya söylenir. Modelin beklentisi tutmazsa senaryo "Şüpheli" olarak raporlanır, CI durmaz.

**Gemini'ye ulaşılamazsa** (kota, zaman aşımı, bozuk plan) depodaki 7 yedek senaryo aynı kurallarla çalışır ve rapora "AI kullanılamadı" yazılır; kota bittiği için CI kırmızı olmaz. CI'da anahtar hiç tanımlı değilse iş kırılır.

**Denendi:** Boş CV denetimi geçici olarak kaldırıldığında ajan "girdiye hata yerine sonuç gösterildi (G3)" ihlaliyle testi kırdı.

---

## 4. Gereksinim → test izlenebilirlik matrisi

Test adları `Sınıf.metot` biçimindedir; `×n`, parametrik testin kaç girdiyle koştuğunu gösterir. Birim ve veri katmanı testleri `src/test/java/com/cvlens/service` ve `repository` altında, entegrasyon testleri `integration/` altında, E2E testleri `e2e/` altındadır.

| Gereksinim | Birim / veri katmanı | Entegrasyon | E2E |
|---|---|---|---|
| **G1** Uyum yüzdesi | `ScoringServiceTest.normalMatchReturnsPartialScoreAndSplitsKeywords`, `scoreIsComputedFromKeywordIntersection ×6`, `fullMatchHasNoMissingKeywords`, `zeroMatchHasNoMatchedKeywords`, `onlySkillsCountWhenPostingListsEnoughSkills`, `ordinaryWordsOfPostingGiveNoPointsToUnrelatedCandidate`, sınır: `postingWithTwoSkillsIsScoredByGeneralWords`, `postingWithThreeSkillsIsScoredBySkills`; ağırlık: `candidateWithOnlyRequiredSkillsGets80`, `candidateWithOnlyPreferredSkillsGets20`, `onlyGroupWithSkillsCountsFully ×4`, `skillInBothSectionsIsOnlyRequired`, `requiredAndPreferredSharesAreAddedBeforeRounding ×6`, `halfPercentIsRoundedUp`; başlıklar: `PostingSectionsTest` (134 test); geçerleme: `ScoringValidationTest.betterCandidateGetsHigherScore ×3` | `AnalysisIntegrationTest.postAnalyzePersistsRecordAndRendersResult`, `postingWithoutEnoughSkillsShowsGeneralMatchNote` | `AnalysisE2ETest.analyzeShowsScoreAndKeywords`, `postingWithoutEnoughSkillsShowsGeneralMatchNote` |
| **G2** Eksik kelimeler, normalizasyon | `ScoringServiceTest.keywordsAreLowercasedDeduplicatedAndStrippedOfPunctuation`, `stopWordsAreRemoved ×8`, `stopWordsDoNotAffectScore`, `singleCharacterWordsAreRemoved`, `SkillCatalogTest` (462 test; listedeki her beceri dahil); bilinen sayılan beceriler: `impliedSkillCountsOnlyForTheCandidate`, `impliedSkillsAreChained`, `shippedImplications ×13`, `candidateWithPostgresqlIsNotMissingSql` | `AnalysisIntegrationTest.postAnalyzePersistsRecordAndRendersResult` | `AnalysisE2ETest.analyzeShowsScoreAndKeywords`, `ordinaryWordsAreNotListedAsMissing` |
| **G3** Geçersiz girdi | `ScoringServiceTest.blankOrNullCvThrows ×4`, `blankOrNullJobDescriptionThrows ×4`, `jobDescriptionWithOnlyStopWordsThrows`, `cvWithoutMeaningfulWordsThrows ×2`, `analyzeAndSaveDoesNotPersistInvalidInput` | `AnalysisIntegrationTest.invalidInputReturnsBadRequestAndSavesNothing` | `AnalysisE2ETest.emptyCvShowsError` |
| **G4** Geçmiş | `AnalysisRepositoryTest` (3 test: kayıt/geri okuma, en yeni önce, aynı zamanda yeni ID önce), `ScoringServiceTest.historyComesFromRepositoryNewestFirst`, `analyzeAndSavePersistsResult` | `AnalysisIntegrationTest.serviceSavesAndReadsBackHistoryNewestFirst`, `homePageListsHistory` | `AnalysisE2ETest.analysisAppearsInHistory` |
| **G5** PDF yükleme | `PdfTextExtractorTest.extractsTextFromPdf`, `extractsTurkishCharacters`, `extractedTextHasNoSurroundingWhitespace` | `PdfUploadIntegrationTest.uploadedPdfIsScoredAndPersisted`, `pdfWinsOverPastedText`, `emptyFilePartFallsBackToPastedText` | `PdfUploadE2ETest.uploadedPdfIsAnalyzedAndItsTextShown` |
| **G6** Hatalı PDF | `PdfTextExtractorTest.rejectsNonPdfContent`, `rejectsPasswordProtectedPdf`, `rejectsPdfWithoutText`, `rejectsNullOrEmptyContent` | `PdfUploadIntegrationTest.invalidPdfReturnsBadRequestKeepsInputsAndSavesNothing`, `pdfWithoutTextReturnsBadRequest`, `UploadLimitIntegrationTest.oversizedUploadShowsFriendlyErrorWithHistory` | `PdfUploadE2ETest.invalidPdfShowsError`, `oversizedPdfShowsSizeErrorAndKeepsInputs` |
| **G7** İlan linki | `JobPostingFetcherTest.extractsReadableTextWithTurkishCharacters`, `keepsAdjacentBlocksAsSeparateWords`, `startsNewLineWhenBlockFollowsText`, `dropsMenusScriptsAndFooters`, `prefersMainContentOverRestOfPage`, `ignoresEmptyMainAndUsesSingleArticle`, `usesWholeBodyWhenThereAreSeveralArticles`, `honoursCharsetFromContentType`, `followsRelativeRedirects`, `followsRelativeRedirectFromLinkWithoutPath`, `followsQueryOnlyRedirect` | `JobLinkIntegrationTest.linkedJobIsScoredPersistedAndShown`, `linkWinsOverPastedText`, `blankLinkFallsBackToPastedText` | `JobLinkE2ETest.linkedJobIsAnalyzedAndItsTextShown` |
| **G8** Link hataları | `JobPostingFetcherTest.explainsHttpErrors ×9`, `rejectsNonHtmlContent ×4`, `rejectsPageWithoutText`, `explainsConnectionFailure`, `explainsUnknownHost`, `rejectsInvalidLink ×8`, `rejectsBlankLink ×3`, `acceptsHighestValidPort` | `JobLinkIntegrationTest.failedLinkKeepsTextsClearsLinkAndSavesNothing`, `malformedLinkReturnsBadRequest`, `invalidPdfKeepsUntriedLink` | `JobLinkE2ETest.userCanPasteTextAfterLinkFails` |
| **G9** Gemini puanı ve öneriler | `GeminiReviewerTest.returnsScoreAndSuggestions`, `requestCarriesKeyInstructionsAndSchema`, `splitAnswerIsJoinedAndThoughtsAreSkipped`, `suggestionsAreSingleLineAndLimited`, `boundaryScoresAreAccepted ×2`, `AnalysisServiceTest.aiReviewIsSavedNextToKeywordScore` | `GeminiIntegrationTest.reviewIsPersistedAndShownWithKeywordScore` | `GeminiE2ETest.aiScoreAndSuggestionsAreShownWhenRequested` |
| **G10** Gemini'siz devam | `GeminiReviewerTest.missingKeyDisablesReviewWithoutRequest ×2`, `busyOrMissingModelFallsBackToSecondModel ×4`, `bothModelsFailing ×3`, `rejectedKeyIsNotRetried ×3`, `unusableResponseIsReported ×19`, `unreachableServerIsReported`, `interruptedRequestKeepsInterruptFlag`, `AnalysisServiceTest.unavailableAiFallsBackToKeywordScore`, `invalidInputDoesNotSpendQuota` | `GeminiIntegrationTest.exhaustedQuotaFallsBackToKeywordScore`, `choiceIsKeptAfterValidationErrorWithoutCallingGemini`, `GeminiDisabledIntegrationTest.missingKeyStillGivesKeywordScore`, `AnalysisServiceTransactionTest.noTransactionIsOpenWhileWaitingForGemini` | `GeminiE2ETest.keywordScoreIsShownWhenQuotaIsExhausted` |
| **G11** Giriş ve kişisel geçmiş | `UserServiceTest` (kayıt kuralları, sınır değerler), `AnalysisRepositoryTest.historyOfOtherUsersIsNotReturned` | `AccessControlIntegrationTest.anonymousVisitorIsSentToLogin ×3`, `registeredUserLogsInAsCandidate`, `historyIsVisibleOnlyToItsOwner`, `requestWithInvalidCsrfTokenIsRejected` | `AccountE2ETest.visitorRegistersLogsInAndLogsOut`, `wrongPasswordShowsError`, `userDoesNotSeeHistoryOfAnother` |
| **G12** Roller | `UserServiceTest.roleOfAnotherUserIsChanged`, `ownRoleCannotBeChanged` | `AccessControlIntegrationTest.onlyAdminOpensUserManagement ×2`, `adminChangesRoleOfOthersButNotOwn` | `AccountE2ETest.adminGivesHrRole` |
| **G13** İlanlar | `HiringServiceTest` | `RecruitmentIntegrationTest.hrCreatesCompanyAndPublishesPosting`, `invalidPostingKeepsInputs`, `closedPostingDisappears` | `RecruitmentE2ETest.hrPublishesAndClosesPosting` |
| **G14** CV ve başvuru | `CandidateServiceTest` | `RecruitmentIntegrationTest.candidateManagesCvs`, `candidateAppliesOnceAndSeesStatusButNotNotes`, `onlyCandidatesApply` | `RecruitmentE2ETest.candidateAddsAndDeletesCv`, `candidateAppliesToPosting` |
| **G15** Değerlendirme ve kayıt | `HiringServiceTest.statusChangeIsAddedToHistoryOnce`, `AuditServiceTest` | `RecruitmentIntegrationTest.hrCannotReachApplicationsOfAnotherCompany`, `rolesCannotOpenPagesOfOthers ×7`, `adminSeesAuditLog` | `RecruitmentE2ETest.hrChangesStatusAndAddsNote`, `adminReadsAuditLog` |
| **G16** Demo verileri | `DemoDataServiceTest` (8 test) | `DemoDataIntegrationTest.demoDataFillsScreens ×7`, `secondClickAddsNothing`, `onlyAdminLoadsDemoData ×2` | `RecruitmentE2ETest.adminFillsScreensWithDemoData` |
| **N1** SSRF | `JobPostingFetcherTest.alwaysRejectsInternalAddresses ×16`, `rejectsInternalAddressWrittenInLink ×3`, `rejectsLoopbackByDefaultWithoutSendingRequest`, `rejectsRedirectToInternalAddress`, `rejectsHostWhenAnyOfItsAddressesIsInternal`, `rejectsInvalidRedirectTarget ×3`, `allowsPublicAddresses ×4` | `JobLinkDefaultSecurityTest.localAddressIsRejectedWithoutSendingRequest` | – |
| **N2** Gizlilik | `ContactInfoMaskerTest.contactInfoIsMasked ×30`, `experienceDetailsAreKept ×10`, `phoneDoesNotSwallowTheNextLine`, `GeminiReviewerTest.contactInfoIsNotSent`, `longTextIsTrimmedAfterMasking`, `malformedKeyIsNeitherThrownNorLeaked`, `AnalysisServiceTest.withoutConsentNothingIsSentToGemini`, `GeminiSettingsTest` (2) | `GeminiIntegrationTest.uncheckedBoxSendsNothingToGemini` | – |
| **N3** Yanıt süresi | `JobPostingFetcherTest.givesUpWhenSiteDoesNotRespond`, `givesUpWhenBodyNeverCompletes`, `interruptedDownloadKeepsInterruptFlag`, `GeminiReviewerTest.stalledResponseIsCutAtTimeout`, `hangingModelLeavesTimeForSecondModel`, `timeoutIsSharedByBothModels`, `slowButTimelyPrimaryModelIsUsed`, `ContactInfoMaskerTest.hugeTextWithoutSeparatorsIsMaskedQuickly`, `addressWithThousandsOfLabelsDoesNotOverflowTheStack` | – | – |
| **N4** Kaynak sınırları | `JobPostingFetcherTest.acceptsPageAtSizeLimitAndRejectsOneByteMore`, `followsUpToThreeRedirectsButNotFour` | `UploadLimitIntegrationTest.oversizedUploadShowsFriendlyErrorWithHistory` | `PdfUploadE2ETest.oversizedPdfShowsSizeErrorAndKeepsInputs`, `pdfAtSizeLimitIsSentToServer` |
| **N5** Çalıştırılabilirlik | – | `HealthControllerTest.healthEndpointReturnsUp` | Docker duman testi (CI `docker` işi) |
| **N6** Test yalıtımı | `FakeJobSite`, `FakeGemini`, sahte DNS çözümleyici; PIT çalışırken JVM yalnızca `localhost`'u çözer (`src/test/pit/hosts`) | `GeminiDisabledIntegrationTest.testsNeverPointToRealGemini` | – |

Her gereksinim en az bir otomatik testle karşılanır. Kullanıcıya görünen fonksiyonel gereksinimlerin (G1–G16) hepsinde ayrıca bir E2E senaryosu vardır.

---

## 5. Sonuçlar

### 5.1 Test kapsamı (JaCoCo)

| Paket | Satır | Dal |
|---|---|---|
| `service` | 674/684 | 324/332 |
| `controller` | 151/159 | 8/8 |
| `model` | 181/192 | 2/2 |
| `config` | 33/33 | 8/8 |
| **Toplam** | **%97,3** | **%97,7** |

Kapsanmayan 29 satır üç gruptur: çağrılmayan getter'lar (`model`, 11 satır); savunma amaçlı kollar, ör. `JobPostingFetcher`'da pratikte oluşmayan istisna türleri ve okunamayan dosya; bir de bu ölçüme girmeyen E2E testlerinin denediği kullanıcı yönetimi sayfası ile İK sayfasının hata mesajı kolu. Rapor: `target/site/jacoco/index.html` (CI artifact'ı `jacoco-coverage-report`).

![JaCoCo kapsam raporu](images/04-jacoco-kapsam.png)

### 5.2 Mutasyon testi (PIT)

Kapsam bir satırın *çalıştığını* gösterir, ama testin oradaki bir hatayı *fark ettiğini* göstermez. PIT bu yüzden koda küçük hatalar (mutant) ekler (ör. `>=` → `>`, bir çağrıyı silme, `true` döndürme) ve testlerden en az birinin kırmızıya dönüp dönmediğine bakar.

| | İlk ölçüm | Testler güçlendirildikten sonra |
|---|---|---|
| Mutant | 153 | 153 |
| Yakalanan (zaman aşımı dahil) | 139 (%91) | **150 (%98)** |
| Hayatta kalan | 10 | 3 |
| Hiçbir testin çalıştırmadığı | 4 | 0 |

Tablo, mutasyon testinin eklendiği PR #10'a aittir. Güncel ölçüm ve kalan mutantların analizi aşağıdadır.

O ölçümde hayatta kalan mutantlar şu test boşluklarını ortaya çıkardı (hepsi kapatıldı):

- HTTP 300'ü başarılı sayan bir değişiklik fark edilmiyordu.
- `240.0.0.0/4` ayrılmış ağının sınırı denenmiyordu.
- En yüksek geçerli port (65535) denenmiyordu.
- Metinden hemen sonra gelen blok öğede satır ayrımı denetlenmiyordu.
- Gemini ana modeline ayrılan süre küçültülse bile testler geçiyordu.
- Boş ilan metni başka bir hata mesajıyla da reddedildiği için doğrulama satırı silinse fark edilmiyordu.
- Kesilen (interrupt) istekler hiç test edilmemişti.

**Zorunlu/tercih ağırlığı eklendikten sonraki analiz.** İlk koşuda 263 mutantın 9'u hayatta kaldı. Her biri tek tek incelendi; satır numaraları son koda aittir:

| Mutant | Karar | Gerekçe / yapılan |
|---|---|---|
| `PostingSections:107`, uzun metinde `return false` → `true` | Test eksikti | Uzun, sıradan bir satır tercih başlığı sayılsa fark edilmiyordu → `longOrdinaryLineIsNotAHeading` |
| `PostingSections:106`, başlık uzunluğu `>` → `>=` | Test eksikti | Tam 60 karakter denenmemişti → `headingHasAtMost60Characters` |
| `PostingSections:85`, `colon < 0` → `<= 0` | Test eksikti | İlk kodda eşdeğerdi; başlık çevresindeki işaretler genişletilince `:Tercihen` satırında fark oluştu → `sentenceMentioningPreferenceIsNotAHeading` |
| `PostingSections`, madde etiketi koşulu `< 0` → `<= 0` | Test eksikti | `:` ile başlayan madde → `labelWithContentChangesOnlyItsOwnLine`; koşul sonra kod sadeleşince kalktı |
| `GeminiReviewer:152`, istisna sarmalama koşulu | Test eksikti | Önceki sürümde "yalnızca log metni değişiyor" diye bırakılmıştı. Log da gözlenebilir bir çıktıdır → `unreachableServerIsReported` artık asıl nedenin loglandığını doğruluyor |
| `PostingSections:88`, `colon >= 0` → `> 0` | Eşdeğer | `:` ilk karakterse başlık metni boştur ve boş metin hiçbir başlıkla eşleşmez |
| `SkillCatalog:162`, döngü sınırı `<` → `<=` | Eşdeğer | Listenin sonunda aday ad kalmadığı için ek adım bir şey yapmaz |
| `ScoringService:163`, harf/rakam filtresi hep `true` | Eşdeğer | Önceki adımlar yalnızca harf veya rakamla başlayan kelimeleri bırakır |
| `GeminiReviewer:141`, `<=` → `<` | Eşdeğer | Metin tam sınırdayken kırpılmış hali kendisidir |

O PR'ın son koşusunda 264 mutantın 260'ı (%98) yakalandı.

**Bilinen sayılan beceriler (`=>`) eklendikten sonra:** 275 mutantın **271'i (%98,5)** yakalandı. Yeni kodun mutantlarından hayatta kalan olmadı; kalan 4 mutant yukarıdaki dört eşdeğer mutanttır. Kod, mutasyon puanını yükseltmek için değiştirilmedi.

**Anlamsız CV denetimi eklendikten sonra:** 276 mutantın **272'si (%98,6)** yakalandı.

**Giriş, roller, ilan ve başvurular eklendikten sonra:** 354 mutantın **350'si (%98,9)** yakalandı; kalan 4 mutant aynı eşdeğer mutantlardır.

**Güncel ölçüm (demo verileri eklendikten sonra):** İlk koşuda puan %95'e indi: demo servisinin 13 mutantı hayatta kaldı, çünkü testler hesapların açıldığını ve kayıtların birbirine bağlandığını denetlemiyordu. `accountsAreCreatedWithTheirRoles` ve `recordsAreLinkedToEachOther` eklendi; 377 mutantın **373'ü (%98,9)** yakalandı, kalan 4 mutant aynı eşdeğer mutantlardır.

Rapor: `target/pit-reports/index.html` (CI artifact'ı `pit-mutation-report`).

![PIT mutasyon raporu](images/05-pit-mutasyon.png)

### 5.3 Geliştirme sırasında giderilen hatalar

Kaynak: git geçmişindeki `fix:` commit'leri ve PR açıklamaları. Her düzeltme bir testle güvence altında; hata geri gelirse CI kırmızıya döner.

| Hata | Düzeltme | Güvence altına alan test |
|---|---|---|
| Aralık dışı port (ör. `:99999`) geçerli link sayılıyordu | Port 65535 ile sınırlandı | `JobPostingFetcherTest.rejectsInvalidLink`, `acceptsHighestValidPort` |
| Sayfa yenilenirken Chrome'un verdiği genel hata E2E testlerini ara sıra düşürüyordu (kararsız test, PR #7) | `HomePage.submit()` içindeki bekleme düzeltildi | Tüm E2E testleri |
| Yükleme sınırını aşan isteklerde Tomcat'in okuyacağı gövde boyutu sınırsızdı | `max-swallow-size` 20MB ile sınırlandı | `UploadLimitIntegrationTest` |
| Bazı iletişim bilgisi biçimleri yeterince gizlenmiyordu | `ContactInfoMasker` kuralları sıkılaştırıldı | `ContactInfoMaskerTest` (43 test) |
| Gemini ana modeli hiç yanıt vermezse (22.12'de CI'daki AI incelemesinde 120 sn yanıt gelmedi) yedek modele süre kalmıyordu | Ana modele sürenin en fazla 2/3'ü veriliyor | `GeminiReviewerTest.hangingModelLeavesTimeForSecondModel`, `slowButTimelyPrimaryModelIsUsed` |
| Kelime puanı ilandaki her kelimeyi eşit sayıyordu; ilgisiz aday uygun adaydan yüksek puan alıyordu. Testler hesabın doğruluğuna bakıyordu, sıralamanın anlamlı olup olmadığına değil; geçerlemede bulundu (bkz. 7) | Puan yalnızca bilişim becerilerinden hesaplanıyor | `ScoringValidationTest` (eski yöntemle 3/3 kırmızı), `onlySkillsCountWhenPostingListsEnoughSkills` |
| Zorunlu ve tercih edilen beceriler eşit sayılıyordu: 3 zorunlu, 5 tercih becerili ilanda yalnız tercihleri bilen aday %63, zorunluların hepsini bilen %38 alıyordu. Önce kırmızı testle gösterildi (`expected: <80> but was: <38>`, `expected: <20> but was: <63>`) | İlan başlıklarına göre ikiye ayrılıyor; puan %80 zorunlu + %20 tercih | `ScoringServiceTest.candidateWithOnlyRequiredSkillsGets80`, `candidateWithOnlyPreferredSkillsGets20`, `PostingSectionsTest` |
| PostgreSQL bilen adaya "SQL eksik", Spring Boot bilene "Java eksik" deniyordu; elle denemede bulundu. Önce kırmızı testle gösterildi (75 beklenen örnekte yalnızca `postgresql` eşleşiyordu) | `skills.txt`'ye "bunu bilen şunu da bilir" ilişkisi (`=>`) eklendi; zincirleme işler, yalnızca CV'ye uygulanır | `ScoringServiceTest.candidateWithPostgresqlIsNotMissingSql`, `SkillCatalogTest.impliedSkillCountsOnlyForTheCandidate`, `impliedSkillsAreChained`, `circularImplicationsEnd`, `implicationMustPointToAListedSkill` |
| Listeye, bir beceri adının içinde geçen bir `!` kalıbı eklenseydi CV okunurken `NullPointerException` oluşacaktı (kod incelemesinde, birleştirilmeden bulundu) | Beceri olmayan kalıplar atlanıyor | `SkillCatalogTest.ignoredPhraseInsideASkillNameIsNotASkill`, `everyShippedSpellingFindsItsOwnSkill` (artık CV tarafını da dener) |
| Beceri listesi okunurken adın sonundaki rakam siliniyordu: "S3" listeye "s" olarak giriyor, "customer's" kelimesi S3 becerisi sayılıyordu (geliştirme sırasında, birleştirilmeden bulundu) | Liste olduğu gibi okunuyor, sürüm numarası yalnızca bilinmeyen kelimede siliniyor | `SkillCatalogTest.ordinaryUsesAreNotRequiredSkills` |
| 7 test boşluğu (bkz. 5.2) | Mutasyon testiyle bulundu, testler eklendi | PIT kapısı (%95) |
| Kesilme (interrupt) testleri sahte sunucunun yanıt hızına bağlıydı | Kod incelemesinde bulundu; sahte sunucu yanıtı geciktiriyor | `interruptedDownloadKeepsInterruptFlag`, `interruptedRequestKeepsInterruptFlag` |
| Gemini beklenirken veritabanı işlemi (ve bağlantısı) açık kalabilirdi | Puan kaydı Gemini çağrısından ayrıldı | `AnalysisServiceTransactionTest` |
| 5MB'ı aşan PDF'de formdaki metinler siliniyordu (G6). Testler yalnızca hata mesajına baktığı için yeşildi; belge ile kod karşılaştırılırken bulundu | Boyut, form gönderilmeden tarayıcıda denetleniyor; sunucudaki sınır yedek olarak duruyor | `PdfUploadE2ETest.oversizedPdfShowsSizeErrorAndKeepsInputs`, `pdfAtSizeLimitIsSentToServer` |
| Anlamlı kelime içermeyen CV ("!!! ... ???") hata yerine %0 puan alıp geçmişe kaydediliyordu (G3). **Yapay zekâ test ajanı buldu:** ilk CI koşusunda senaryoyu Gemini üretti, rapor "Şüpheli" olarak işaretledi | CV'de anlamlı kelime yoksa hata veriliyor; durum ajanın yedek senaryolarına da eklendi | `ScoringServiceTest.cvWithoutMeaningfulWordsThrows ×2` |
| Docker'da geçmişteki analiz saatleri 3 saat geri görünüyordu: konteyner UTC kullanıyordu (17:45 yerine 14:45). Gerçek Gemini denemesinde bulundu (bkz. 7) | İmajın saat dilimi `Europe/Istanbul` yapıldı (`Dockerfile`), hazır GHCR imajı için de geçerli | `scripts/docker-smoke-test.sh` saat kontrolü (eski imajda kırmızı: `Beklenen saat 17:54, gelen 14:54`) |

---

## 6. CI/CD kalite kapıları

`.github/workflows/ci.yml` her PR'da ve `main`'e her birleştirmede çalışır:

```mermaid
flowchart LR
    A([Push / PR]) --> U[Unit]
    U --> I[Integration<br/>JaCoCo ≥ %80]
    U --> M[Mutasyon testi<br/>PIT ≥ %95]
    I --> E[Selenium E2E<br/>Headless Chrome]
    E --> G[AI Agent testi<br/>Gemini + Selenium]
    I --> D[Docker build<br/>+ duman testi]
    M --> Y[Deploy<br/>yalnızca main]
    D --> Y
    G --> Y
    A --> R[Gemini PR incelemesi]
```

| İş | Kapı | Başarısız olursa |
|---|---|---|
| Unit Tests | Tüm birim testleri yeşil | Diğer işler başlamaz |
| Integration Tests | Tüm entegrasyon testleri yeşil, iki işin toplam satır kapsamı ≥ %80 | E2E, AI Agent, Docker ve Deploy başlamaz |
| Mutation Tests (PIT) | Mutasyon puanı ≥ %95 | PR kırmızı, rapor artifact olarak yüklenir |
| Selenium E2E Tests | 23 senaryo yeşil | Ekran görüntüsü ve sayfa kaynağı artifact olarak yüklenir |
| AI Agent Tests | Hiçbir senaryo bir kuralı ihlal etmez | Rapor iş özetine yazılır ve artifact olarak yüklenir |
| Docker Build & Smoke Test | İmaj derlenir, HEALTHCHECK `healthy`, duman testi geçer | Konteyner logları yazdırılır |
| Deploy (yalnızca `main`) | Önceki işlerin hepsi yeşil; GHCR'a yüklenen imaj indirilip başlatılır, `healthy` olur ve duman testini geçer | Konteyner logları yazdırılır, imaj `latest` etiketini almaz. `main`'de daha yeni bir commit varsa eski imaj da `latest` olmaz |
| AI Review | Bilgilendirme amaçlı yorum | PR'ı engellemez |

Her işin özeti (kapsam tablosu, mutasyon tablosu, imaj boyutu) GitHub Actions iş özetine yazılır. Ayrıca AGENTS.md'ye göre `./mvnw test` yeşil olmadan hiçbir değişiklik tamamlanmış sayılmaz; testi atlamak (`@Disabled`, `-DskipTests`) veya zayıflatmak yasaktır.

---

## 7. Geçerleme

Geçerleme "kullanıcının işini görüyor mu?" sorusuna cevap arar:

- **Kullanıcı senaryoları (E2E):** 23 Selenium testi uygulamayı gerçek tarayıcıda, kullanıcının yapacağı gibi kullanır: metin yapıştırma, PDF yükleme, link verme, hatalı girdi, bilişim dışı ilan, Gemini açık/kapalı, geçmişi görme, kayıt ve giriş, rol atama, ilan yayımlama, başvurma, değerlendirme ve demo verileri ekleme.
- **Üretim imajı:** Duman testi testlerin değil, kullanıcıya gidecek Docker imajının kendisini çalıştırır.
- **Örnek verilerle elle deneme:** Aşağıdaki ekran görüntüleri demo verileriyle alındı.

| Ana sayfa | Analiz sonucu | Hata mesajı |
|---|---|---|
| ![Ana sayfa](images/01-ana-sayfa.png) | ![Analiz sonucu](images/02-analiz-sonucu.png) | ![Hata mesajı](images/03-hata-mesaji.png) |

| Giriş | Adayın başvuruları | İK değerlendirmesi |
|---|---|---|
| ![Giriş sayfası](images/09-giris.png) | ![Başvurularım](images/10-basvurularim.png) | ![İK başvuru sayfası](images/11-ik-basvurular.png) |

### Gerçek Gemini ile elle deneme (31.12.2026)

Otomatik testler sahte Gemini kullandığı için, uygulama Docker imajında gerçek API anahtarıyla ve kurgusal CV'lerle denendi. İlan her denemede aynıydı: Java backend geliştirici.

| Kurgusal CV | AI puanı | Kelime puanı | Yanıt süresi |
|---|---|---|---|
| Java geliştirici (PostgreSQL, Mockito ve Docker eksik), 1. deneme | %85 | %60 | 22 sn |
| Aynı CV, 2. deneme (ekran görüntüsü) | %75 | %60 | 9 sn |
| Pastane şefi (ilgisiz) | %0 | %0 | 22 sn |

![Gerçek Gemini yanıtı: AI puanı, Türkçe öneriler ve kelime puanı](images/08-ai-sonucu.png)

Bu görüntü denemenin yapıldığı gündendir ve arayüzün önceki tasarımını gösterir.

- **Sonuç:** Üç denemede de puan ve Türkçe öneriler geldi (G9); uygun aday ilgisiz adaydan açıkça yüksek puan aldı.
- **Yedek model gerçek koşulda çalıştı (G10):** Ana model (`gemini-flash-latest`) iki istekte 20 sn içinde yanıt vermedi, birinde HTTP 503 döndü. Üç sonuç da yedek modelden (`gemini-flash-lite-latest`) geldi; ana modelin başarılı yanıtı uygulama içinde henüz görülmedi.
- **AI puanı sabit değildir:** Aynı CV ve ilan %85 ve %75 aldı. Kelime puanı ise her seferinde aynıdır.

### Puanlamanın geçerlemesi

Soru: *Puan, bir insanın yapacağı aday sıralamasını veriyor mu?* 3 kurgusal ilan (biri İngilizce) ve her birine 3 CV yazıldı: uygun, kısmen uygun ve ilanın sıradan ifadelerini ("takım çalışmasına yatkın", "dinamik ortam") bilerek tekrar eden ilgisiz aday. Metinler (`src/test/resources/validation`) beceri listesi görülmeden, yapay zekâ ile yazdırıldı ve puana göre değiştirilmedi.

| İlan | Eski yöntem (uygun / kısmen / ilgisiz) | Beceri puanı, ilk ölçüm | Beceri puanı, düzeltmelerden sonra | %80 zorunlu + %20 tercih | Bilinen sayılan becerilerle (güncel) |
|---|---|---|---|---|---|
| Java backend | 17 / 9 / **20** | 54 / 17 / 0 | 63 / 17 / 0 | 68 / 20 / 0 | **70 / 20 / 0** |
| Frontend (İngilizce) | 18 / 14 / **32** | 80 / 45 / 0 | 80 / 45 / 0 | 80 / 45 / 0 | **85 / 45 / 0** |
| Veri mühendisi | 16 / 8 / **31** | 56 / 38 / 0 | 53 / 35 / 0 | 54 / 37 / 0 | **73 / 37 / 0** |

Eski yöntemde üç ilanda da en yüksek puanı ilgisiz aday alıyordu. İlk ölçümden ve kod incelemesinden sonra ek almış kavramlar ("mikroservise"), farklı yazımlar ve eksik beceriler (ör. EKS) eklendi; veri ilanında puan bu yüzden biraz düştü, çünkü ilan artık bir beceri daha istiyor. Son sütunda artış yalnızca uygun adaylardadır: CV'deki araçların gerektirdiği `agile` (Java), `ci/cd` (Frontend), `aws`, `git` ve `ci/cd` (veri) artık eksik görünmüyor. `ScoringValidationTest` bu sıralamayı her CI koşusunda denetler.

**Bu sonucun sınırları:** Java ve frontend metinleri liste yazılırken görülmüştü; listeden gerçekten bağımsız tek ilk ölçüm veri mühendisi ilanınınkidir (56 / 38 / 0). Liste sonra bu metinlere bakılarak da iyileştirildiği için dokuz çift artık bağımsız kanıt değil, regresyon testidir. Örnek küçüktür: sıralamanın doğru yönde olduğunu gösterir, yüzdelerin mutlak doğruluğunu değil. Gerçek ilan ve CV'lerle denemek sonraki adımdır.

### Geçerleme bulguları ve bilinen sınırlamalar

- **Beceri listesi elle tutulur** (`src/main/resources/skills.txt`). Listede olmayan bir teknoloji puana ve eksik listesine girmez; eklemek için dosyaya bir satır yazmak yeterlidir.
- **"Bunu bilen şunu da bilir" ilişkileri varsayımdır ve elle seçilir** (45 satır). Yalnızca biri olmadan diğeri kullanılamayacak kadar yakın beceriler eklendi; tartışmalı olanlar (ör. Kubernetes → Docker, C# → .NET) eklenmedi. Yine de istisnalar olabilir: S3 kullanan herkes AWS'yi iyi bilmez. CV'de sıradan anlamıyla geçen bir kelime de zinciri başlatır: "Spring 2023 semester" Spring ve Java'yı, "express ideas clearly" Express, Node.js ve JavaScript'i var sayar. Ekranda, metinlerden birinde bu adla geçmeyen eşleşmeler noktalı çizgiyle gösterilir; nedeninin başka bir yazım mı yoksa böyle bir ilişki mi olduğu belirtilmez.
- **Puan yalnızca bilişim ilanları içindir.** Diğer mesleklerin ilanlarında genel kelimeler karşılaştırılır ve bu, ekranda belirtilir.
- **Rol değişikliği hemen geçerli olmaz**, kullanıcının bir sonraki girişini bekler. Kayıtta e-postanın sahibi doğrulanmaz ve giriş denemesi sayısı sınırlı değildir; uygulama herkese açık yayımlanmadan önce çözülmelidir.
- **Olumsuz ifadeler anlaşılmaz.** "Kubernetes bilmiyorum" veya "no experience with AWS" yazan CV'de bu beceriler var sayılır; ilandaki "Java gerekmez" de Java'yı istenen beceri yapar.
- **Zorunlu/tercih ayrımı yalnızca başlıklara bakar.** "Tercih Sebebi", "Nice to have" gibi başlıklar ve "Tercihen: ..." etiketi tanınır; "Kubernetes deneyimi tercih sebebidir" gibi cümle içi tercihler zorunlu sayılır. Tanınmayan bir başlık bölümü değiştirmez. Ekranda hangi becerinin zorunlu olduğu ayrıca gösterilmez.
- **Puan anlam bilmez:** "Kafka veya RabbitMQ" seçeneğinde ikisini de ister, becerinin ne kadar iyi bilindiğini ölçmez. Bu yüzden uygun adaylar da %100 almaz. Daha isabetli değerlendirme için isteğe bağlı Gemini puanı vardır (G9).
- **Giriş isteyen veya içeriği JavaScript ile yüklenen ilan siteleri** (ör. LinkedIn) okunamayabilir. Bu durumda kullanıcıya metni yapıştırması söylenir (G8).
- **Büyük PDF'de metinlerin korunması** tarayıcıdaki JavaScript denetimine dayanır. JavaScript kapalıysa 6MB üstü istekte anlaşılır hata sayfası döner ama form boşalır; 5-6MB arasında yalnızca genel 413 hatası görünür (G6).
- **Taranmış (görüntü) PDF'ler** metin içermediği için okunamaz; OCR kapsam dışıdır (G6).
- **Gerçek Gemini yanıtı** otomatik testlerde denenmez (testler internete çıkmaz, N6); yalnızca elle denendi (bkz. "Gerçek Gemini ile elle deneme"). Tekrarlamak için: `GEMINI_API_KEY=... docker compose up --build`.
- **AI önerileri adayda olmayan deneyimi varmış gibi yazabilir.** Elle denemede CV'de PostgreSQL yokken "PostgreSQL deneyiminizi ... CV'nize ekleyin" önerisi geldi. Öneriler, yalnızca gerçekten sahip olunan deneyim için uygulanmalıdır.
- H2 bellek içidir; uygulama yeniden başlatılınca geçmiş silinir.

---

## 8. Testleri çalıştırma

```bash
./mvnw test                                   # tüm testler + JaCoCo kapısı (E2E için Chrome gerekir)
./mvnw test -DexcludedGroups=e2e              # sadece unit + entegrasyon (CI'daki iki işin toplam kapsamı)
./mvnw test -Dgroups=e2e -Djacoco.skip=true   # sadece Selenium E2E
./mvnw test-compile pitest:mutationCoverage -Djacoco.skip=true   # mutasyon testi (~1 dk)
docker compose up --build -d && scripts/docker-smoke-test.sh http://localhost:8080   # duman testi
```

Raporlar: `target/site/jacoco/index.html` (kapsam), `target/pit-reports/index.html` (mutasyon), `target/surefire-reports/` (test sonuçları), `target/e2e-screenshots/` (başarısız E2E).
