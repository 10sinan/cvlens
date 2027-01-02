package com.cvlens.service;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cvlens.model.ApplicationStatus;
import com.cvlens.model.Company;
import com.cvlens.model.JobApplication;
import com.cvlens.model.JobPosting;
import com.cvlens.model.Skill;
import com.cvlens.repository.CompanyRepository;
import com.cvlens.repository.JobApplicationRepository;
import com.cvlens.repository.JobPostingRepository;
import com.cvlens.repository.SkillRepository;
import com.cvlens.repository.UserRepository;

/** İK işlemleri. {@code hrEmail} her metotta sahiplik denetimi içindir: İK yalnızca kendi şirketini yönetir. */
@Service
public class HiringService {

    private static final int MAX_TITLE = 150;
    private static final int MAX_DESCRIPTION = 20_000;
    private static final int MAX_NOTE = 1000;

    private final CompanyRepository companies;
    private final JobPostingRepository postings;
    private final JobApplicationRepository applications;
    private final SkillRepository skills;
    private final UserRepository users;
    private final SkillCatalog skillCatalog;
    private final ScoringService scoringService;
    private final AuditService audit;

    public HiringService(CompanyRepository companies, JobPostingRepository postings,
                         JobApplicationRepository applications, SkillRepository skills, UserRepository users,
                         SkillCatalog skillCatalog, ScoringService scoringService, AuditService audit) {
        this.companies = companies;
        this.postings = postings;
        this.applications = applications;
        this.skills = skills;
        this.users = users;
        this.skillCatalog = skillCatalog;
        this.scoringService = scoringService;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Optional<Company> findCompany(String hrEmail) {
        return companies.findByOwnerEmail(hrEmail);
    }

    @Transactional
    public Company createCompany(String name, String hrEmail) {
        String companyName = Texts.require(name, "Şirket adı", MAX_TITLE);
        if (companies.findByOwnerEmail(hrEmail).isPresent()) {
            throw new IllegalArgumentException("Zaten bir şirketiniz var.");
        }
        Company company = companies.save(new Company(companyName, users.findByEmail(hrEmail)
                .orElseThrow(() -> new NotFoundException("Kullanıcı bulunamadı."))));
        audit.log(hrEmail, "Şirket oluşturdu: " + companyName);
        return company;
    }

    /** İlanı yayımlar; istenen beceriler metinden çıkarılıp zorunlu/tercih olarak kaydedilir. */
    @Transactional
    public JobPosting publish(String title, String description, String hrEmail) {
        Company company = companies.findByOwnerEmail(hrEmail)
                .orElseThrow(() -> new IllegalArgumentException("Önce şirketinizi ekleyin."));
        String postingTitle = Texts.require(title, "İlan başlığı", MAX_TITLE);
        String text = Texts.require(description, "İlan metni", MAX_DESCRIPTION);
        if (scoringService.extractKeywords(text).isEmpty()) {
            throw new IllegalArgumentException("İlan metninde anlamlı bir kelime bulunamadı.");
        }
        JobPosting posting = new JobPosting(company, postingTitle, text);
        PostingSections sections = PostingSections.of(text);
        Set<String> required = skillCatalog.requiredBy(sections.required());
        Set<String> preferred = skillCatalog.requiredBy(sections.preferred());
        preferred.removeAll(required);
        required.forEach(name -> posting.addSkill(skill(name), true));
        preferred.forEach(name -> posting.addSkill(skill(name), false));
        audit.log(hrEmail, "İlan yayımladı: " + postingTitle);
        return postings.save(posting);
    }

    @Transactional(readOnly = true)
    public List<JobPosting> findPostings(String hrEmail) {
        return postings.findAllByCompanyOwnerEmailOrderByIdDesc(hrEmail);
    }

    @Transactional(readOnly = true)
    public JobPosting findPosting(long postingId, String hrEmail) {
        return postings.findByIdAndCompanyOwnerEmail(postingId, hrEmail)
                .orElseThrow(() -> new NotFoundException("İlan bulunamadı."));
    }

    @Transactional
    public void close(long postingId, String hrEmail) {
        JobPosting posting = findPosting(postingId, hrEmail);
        posting.close();
        audit.log(hrEmail, "İlanı kapattı: " + posting.getTitle());
    }

    /** İlana gelen başvurular, en uygun aday önce. */
    @Transactional(readOnly = true)
    public List<JobApplication> findApplications(long postingId, String hrEmail) {
        return applications.findAllByPostingIdOrderByMatchScoreDescIdAsc(findPosting(postingId, hrEmail).getId());
    }

    @Transactional
    public JobApplication changeStatus(long applicationId, ApplicationStatus status, String hrEmail) {
        JobApplication application = findApplication(applicationId, hrEmail);
        if (application.getStatus() == status) {
            throw new IllegalArgumentException("Başvuru zaten bu durumda.");
        }
        application.changeStatus(status);
        audit.log(hrEmail, "Başvuru durumu: " + application.getCandidate().getEmail() + " → " + status.getLabel());
        return application;
    }

    @Transactional
    public JobApplication addNote(long applicationId, String text, String hrEmail) {
        JobApplication application = findApplication(applicationId, hrEmail);
        application.addNote(Texts.require(text, "Not", MAX_NOTE));
        return application;
    }

    private JobApplication findApplication(long applicationId, String hrEmail) {
        return applications.findByIdAndPostingCompanyOwnerEmail(applicationId, hrEmail)
                .orElseThrow(() -> new NotFoundException("Başvuru bulunamadı."));
    }

    private Skill skill(String name) {
        return skills.findByName(name).orElseGet(() -> skills.save(new Skill(name)));
    }
}
