package com.cvlens.model;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/** Bir şirketin yayımladığı iş ilanı. Kapatılan ilan listelenmez ve başvuru almaz. */
@Entity
@Table(name = "job_postings")
public class JobPosting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private Company company;

    @Column(nullable = false, length = 150)
    private String title;

    @Lob
    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private boolean open = true;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "posting", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("id")
    private Set<PostingSkill> skills = new LinkedHashSet<>();

    protected JobPosting() {
        // JPA için
    }

    public JobPosting(Company company, String title, String description) {
        this.company = company;
        this.title = title;
        this.description = description;
    }

    public void addSkill(Skill skill, boolean required) {
        skills.add(new PostingSkill(this, skill, required));
    }

    public void close() {
        open = false;
    }

    public Long getId() {
        return id;
    }

    public Company getCompany() {
        return company;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public boolean isOpen() {
        return open;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Set<PostingSkill> getSkills() {
        return skills;
    }
}
