package com.cvlens.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** İlanın istediği beceri; zorunlu ya da tercih edilen. */
@Entity
@Table(name = "posting_skills")
public class PostingSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private JobPosting posting;

    @ManyToOne(optional = false)
    private Skill skill;

    @Column(nullable = false)
    private boolean required;

    protected PostingSkill() {
        // JPA için
    }

    public PostingSkill(JobPosting posting, Skill skill, boolean required) {
        this.posting = posting;
        this.skill = skill;
        this.required = required;
    }

    public Long getId() {
        return id;
    }

    public JobPosting getPosting() {
        return posting;
    }

    public Skill getSkill() {
        return skill;
    }

    public boolean isRequired() {
        return required;
    }
}
