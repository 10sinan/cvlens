package com.cvlens.model;

import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Adayın bir ilana başvurusu. Uyum puanı başvuru anında hesaplanır. */
@Entity
@Table(name = "applications", uniqueConstraints = @UniqueConstraint(columnNames = {"posting_id", "candidate_id"}))
public class JobApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private JobPosting posting;

    @ManyToOne(optional = false)
    private UserAccount candidate;

    @ManyToOne(optional = false)
    private Cv cv;

    @Column(nullable = false)
    private int matchScore;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status = ApplicationStatus.YENI;

    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("id")
    private Set<ApplicationEvent> events = new LinkedHashSet<>();

    @OneToMany(mappedBy = "application", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("id")
    private Set<ApplicationNote> notes = new LinkedHashSet<>();

    protected JobApplication() {
        // JPA için
    }

    public JobApplication(JobPosting posting, Cv cv, int matchScore) {
        this.posting = posting;
        this.cv = cv;
        this.candidate = cv.getOwner();
        this.matchScore = matchScore;
        changeStatus(ApplicationStatus.YENI);
    }

    /** Durumu değiştirir ve adayın göreceği geçmişe ekler. */
    public void changeStatus(ApplicationStatus newStatus) {
        status = newStatus;
        events.add(new ApplicationEvent(this, newStatus));
    }

    public void addNote(String text) {
        notes.add(new ApplicationNote(this, text));
    }

    public Long getId() {
        return id;
    }

    public JobPosting getPosting() {
        return posting;
    }

    public UserAccount getCandidate() {
        return candidate;
    }

    public Cv getCv() {
        return cv;
    }

    public int getMatchScore() {
        return matchScore;
    }

    public ApplicationStatus getStatus() {
        return status;
    }

    public Set<ApplicationEvent> getEvents() {
        return events;
    }

    public Set<ApplicationNote> getNotes() {
        return notes;
    }
}
