package com.cvlens.support;

import java.util.List;

import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Component;

import com.cvlens.repository.AnalysisRepository;
import com.cvlens.repository.AuditLogRepository;
import com.cvlens.repository.CompanyRepository;
import com.cvlens.repository.CvRepository;
import com.cvlens.repository.JobApplicationRepository;
import com.cvlens.repository.JobPostingRepository;
import com.cvlens.repository.UserRepository;

/** Bellek içi veritabanını testler paylaşır; kayıtları yabancı anahtar sırasına uyarak siler. */
@Component
public class DatabaseCleaner {

    private final List<CrudRepository<?, ?>> childrenFirst;

    DatabaseCleaner(JobApplicationRepository applications, JobPostingRepository postings, CompanyRepository companies,
                    CvRepository cvs, UserRepository users, AnalysisRepository analyses, AuditLogRepository logs) {
        this.childrenFirst = List.of(applications, postings, companies, cvs, users, analyses, logs);
    }

    public void clean() {
        childrenFirst.forEach(CrudRepository::deleteAll);
    }
}
