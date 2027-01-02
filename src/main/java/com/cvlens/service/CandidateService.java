package com.cvlens.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cvlens.model.Cv;
import com.cvlens.model.JobApplication;
import com.cvlens.model.JobPosting;
import com.cvlens.repository.CvRepository;
import com.cvlens.repository.JobApplicationRepository;
import com.cvlens.repository.JobPostingRepository;
import com.cvlens.repository.UserRepository;

/** Aday işlemleri: kayıtlı CV'ler, açık ilanlar ve başvurular. */
@Service
public class CandidateService {

    private static final int MAX_TITLE = 150;
    private static final int MAX_CV = 50_000;

    private final CvRepository cvs;
    private final JobPostingRepository postings;
    private final JobApplicationRepository applications;
    private final UserRepository users;
    private final ScoringService scoringService;
    private final AuditService audit;

    public CandidateService(CvRepository cvs, JobPostingRepository postings, JobApplicationRepository applications,
                            UserRepository users, ScoringService scoringService, AuditService audit) {
        this.cvs = cvs;
        this.postings = postings;
        this.applications = applications;
        this.users = users;
        this.scoringService = scoringService;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Cv> findCvs(String email) {
        return cvs.findAllByOwnerEmailOrderByIdDesc(email);
    }

    @Transactional
    public Cv addCv(String title, String text, String email) {
        String cvTitle = Texts.require(title, "CV adı", MAX_TITLE);
        String cvText = Texts.require(text, "CV metni", MAX_CV);
        if (scoringService.extractKeywords(cvText).isEmpty()) {
            throw new IllegalArgumentException("CV metninde anlamlı bir kelime bulunamadı.");
        }
        return cvs.save(new Cv(users.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı.")), cvTitle, cvText));
    }

    @Transactional
    public void deleteCv(long cvId, String email) {
        Cv cv = findCv(cvId, email);
        if (applications.existsByCvId(cvId)) {
            throw new IllegalArgumentException("Bu CV ile başvuru yaptınız, silinemez.");
        }
        cvs.delete(cv);
    }

    @Transactional(readOnly = true)
    public List<JobPosting> findOpenPostings() {
        return postings.findAllByOpenTrueOrderByIdDesc();
    }

    @Transactional(readOnly = true)
    public JobPosting findOpenPosting(long postingId) {
        return postings.findById(postingId).filter(JobPosting::isOpen)
                .orElseThrow(() -> new NotFoundException("İlan bulunamadı veya kapandı."));
    }

    @Transactional(readOnly = true)
    public boolean hasApplied(long postingId, String email) {
        return applications.existsByPostingIdAndCandidateEmail(postingId, email);
    }

    /** Seçilen CV'yi ilana göre puanlayıp başvuruyu kaydeder. */
    @Transactional
    public JobApplication apply(long postingId, long cvId, String email) {
        JobPosting posting = findOpenPosting(postingId);
        Cv cv = findCv(cvId, email);
        if (hasApplied(postingId, email)) {
            throw new IllegalArgumentException("Bu ilana zaten başvurdunuz.");
        }
        int score = scoringService.score(cv.getText(), posting.getDescription()).matchScore();
        audit.log(email, "Başvurdu: " + posting.getTitle());
        return applications.save(new JobApplication(posting, cv, score));
    }

    @Transactional(readOnly = true)
    public List<JobApplication> findApplications(String email) {
        return applications.findAllByCandidateEmailOrderByIdDesc(email);
    }

    private Cv findCv(long cvId, String email) {
        return cvs.findByIdAndOwnerEmail(cvId, email)
                .orElseThrow(() -> new NotFoundException("CV bulunamadı."));
    }
}
