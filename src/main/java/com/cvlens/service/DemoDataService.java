package com.cvlens.service;

import java.util.List;
import java.util.UUID;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cvlens.model.ApplicationStatus;
import com.cvlens.model.RoleName;
import com.cvlens.repository.UserRepository;

/**
 * Gösterimde ekranlar dolu görünsün diye uydurma şirket, ilan, CV, başvuru ve analizler ekler.
 *
 * <p>Kayıtlar normal servislerden geçer; puanlar gerçekten hesaplanır. Yapay zekâ puanı uydurulmaz, boş kalır.
 */
@Service
public class DemoDataService {

    static final String CANDIDATE = "aday@cvlens.local";
    static final String HR = "ik@cvlens.local";
    /** Yalnızca bu sınıf açar; varsa demo veriler eklenmiş demektir. */
    private static final String OTHER_HR = "mert@demo.example";
    private static final String ELIF = "elif@demo.example";
    private static final String BURAK = "burak@demo.example";
    private static final String ZEYNEP = "zeynep@demo.example";

    private static final String BACKEND_JOB = """
            Sipariş ve ödeme servislerimizi geliştirecek bir ekip arkadaşı arıyoruz.

            Aranan nitelikler
            - Java ve Spring Boot ile servis geliştirmiş olmak
            - PostgreSQL ve SQL bilgisi
            - Docker ile çalışmış olmak
            - Git ve JUnit kullanmak

            Tercih sebebi
            - Kafka
            - Kubernetes""";
    private static final String PLATFORM_JOB = """
            Servislerimizin çalıştığı altyapıyı kuracak ve izleyecek bir mühendis arıyoruz.

            Aranan nitelikler
            - Linux, Docker ve Kubernetes deneyimi
            - Terraform ile altyapı yönetimi
            - CI/CD süreçleri kurmuş olmak
            - Python

            Tercih sebebi
            - AWS
            - Prometheus ve Grafana""";
    private static final String FRONTEND_JOB = """
            Müşteri panelimizi yenileyecek bir arayüz geliştirici arıyoruz.

            Aranan nitelikler
            - React ve TypeScript
            - HTML, CSS ve JavaScript
            - Git

            Tercih sebebi
            - Next.js
            - Figma""";
    private static final String DATA_JOB = """
            Satış verilerini raporlayacak bir veri analisti arıyoruz.

            Aranan nitelikler
            - SQL ve Python
            - Power BI veya Tableau

            Tercih sebebi
            - Apache Spark""";

    private static final String BACKEND_CV = """
            Backend geliştirici, 4 yıl deneyim

            Bir lojistik firmasında sipariş servislerini Java 17 ve Spring Boot ile geliştirdim.
            Verileri PostgreSQL üzerinde tuttum, testleri JUnit ile yazdım.

            Yetkinlikler: Java, Spring Boot, PostgreSQL, Docker, Git, REST, Linux""";
    private static final String PLATFORM_CV = """
            Backend geliştirici, altyapıya geçmek istiyor

            Servisleri Docker ile paketledim, CI/CD adımlarını GitHub Actions ile kurdum.

            Yetkinlikler: Linux, Docker, Python, Git""";
    private static final String ELIF_CV = """
            Kıdemli backend geliştirici, 7 yıl deneyim

            Ödeme sistemlerinde Java, Spring Boot ve Kafka kullandım; servisleri Kubernetes üzerinde çalıştırdım.

            Yetkinlikler: Java, Spring Boot, PostgreSQL, Kafka, Docker, Kubernetes, JUnit, Git""";
    private static final String BURAK_CV = """
            Frontend geliştirici, 3 yıl deneyim

            E-ticaret sitesinin arayüzünü React ve TypeScript ile geliştirdim.

            Yetkinlikler: React, TypeScript, JavaScript, HTML, CSS, Git""";
    private static final String ZEYNEP_CV = """
            Yeni mezun bilgisayar mühendisi

            Bitirme projemde Java ile bir envanter uygulaması yazdım, verileri MySQL üzerinde tuttum.

            Yetkinlikler: Java, MySQL, Git""";

    private final UserRepository users;
    private final UserService userService;
    private final HiringService hiring;
    private final CandidateService candidates;
    private final ScoringService scoring;

    public DemoDataService(UserRepository users, UserService userService, HiringService hiring,
                           CandidateService candidates, ScoringService scoring) {
        this.users = users;
        this.userService = userService;
        this.hiring = hiring;
        this.candidates = candidates;
        this.scoring = scoring;
    }

    /**
     * @param adminEmail işlemi yapan yönetici; kendi analiz geçmişi de dolar
     * @throws IllegalArgumentException demo veriler daha önce eklendiyse
     */
    @Transactional
    public void load(String adminEmail) {
        if (users.findByEmail(OTHER_HR).isPresent()) {
            throw new IllegalArgumentException("Demo veriler zaten ekli.");
        }
        addUser("Deneme İK", HR, RoleName.IK);
        addUser("Mert Aksoy", OTHER_HR, RoleName.IK);
        addUser("Deneme Aday", CANDIDATE, RoleName.ADAY);
        addUser("Elif Kaya", ELIF, RoleName.ADAY);
        addUser("Burak Demir", BURAK, RoleName.ADAY);
        addUser("Zeynep Arslan", ZEYNEP, RoleName.ADAY);

        addCompany("Kuzey Yazılım", HR);
        addCompany("Pusula Teknoloji", OTHER_HR);
        long dataJob = publish("Veri Analisti", DATA_JOB, HR);
        long frontendJob = publish("Frontend Geliştirici", FRONTEND_JOB, OTHER_HR);
        long platformJob = publish("Platform Mühendisi", PLATFORM_JOB, HR);
        long backendJob = publish("Java Backend Geliştirici", BACKEND_JOB, HR);
        hiring.close(dataJob, HR);

        long platformCv = addCv("Platform CV", PLATFORM_CV, CANDIDATE);
        long backendCv = addCv("Backend CV", BACKEND_CV, CANDIDATE);
        long elifCv = addCv("Özgeçmiş", ELIF_CV, ELIF);
        long burakCv = addCv("Özgeçmiş", BURAK_CV, BURAK);
        long zeynepCv = addCv("Özgeçmiş", ZEYNEP_CV, ZEYNEP);

        long rejected = apply(frontendJob, backendCv, CANDIDATE);
        hiring.changeStatus(rejected, ApplicationStatus.INCELENIYOR, OTHER_HR);
        hiring.changeStatus(rejected, ApplicationStatus.RET, OTHER_HR);
        apply(platformJob, platformCv, CANDIDATE);
        long inReview = apply(backendJob, backendCv, CANDIDATE);
        hiring.changeStatus(inReview, ApplicationStatus.INCELENIYOR, HR);
        hiring.addNote(inReview, "Teknik görüşmeye çağrılacak.", HR);
        long accepted = apply(backendJob, elifCv, ELIF);
        hiring.changeStatus(accepted, ApplicationStatus.INCELENIYOR, HR);
        hiring.changeStatus(accepted, ApplicationStatus.KABUL, HR);
        hiring.addNote(accepted, "Kafka deneyimi güçlü, teklif gönderildi.", HR);
        apply(backendJob, zeynepCv, ZEYNEP);
        apply(frontendJob, burakCv, BURAK);

        analyzeAs(CANDIDATE, ZEYNEP_CV, BACKEND_JOB);
        analyzeAs(CANDIDATE, PLATFORM_CV, PLATFORM_JOB);
        analyzeAs(CANDIDATE, BACKEND_CV, BACKEND_JOB);
        analyzeAs(adminEmail, BURAK_CV, FRONTEND_JOB);
        analyzeAs(adminEmail, ELIF_CV, BACKEND_JOB);
    }

    /** Deneme hesabı zaten açıksa olduğu gibi kalır. Yeni hesapların şifresi rastgeledir, bu hesaplara girilemez. */
    private void addUser(String name, String email, RoleName role) {
        if (users.findByEmail(email).isEmpty()) {
            userService.register(name, email, UUID.randomUUID().toString(), role);
        }
    }

    private void addCompany(String name, String hrEmail) {
        if (hiring.findCompany(hrEmail).isEmpty()) {
            hiring.createCompany(name, hrEmail);
        }
    }

    private long publish(String title, String description, String hrEmail) {
        return hiring.publish(title, description, hrEmail).getId();
    }

    private long addCv(String title, String text, String email) {
        return candidates.addCv(title, text, email).getId();
    }

    private long apply(long postingId, long cvId, String email) {
        return candidates.apply(postingId, cvId, email).getId();
    }

    /** Analizin sahibi giriş yapan kullanıcıdan alınır ({@code AuditingConfig}); kayıt süresince o kullanıcı olunur. */
    private void analyzeAs(String email, String cvText, String jobText) {
        SecurityContext original = SecurityContextHolder.getContext();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(email, null, List.of()));
        SecurityContextHolder.setContext(context);
        try {
            scoring.analyzeAndSave(cvText, jobText);
        } finally {
            SecurityContextHolder.setContext(original);
        }
    }
}
