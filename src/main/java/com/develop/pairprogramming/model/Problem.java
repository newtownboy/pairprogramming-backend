package com.develop.pairprogramming.model;

import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;

@Getter
@Entity
public class Problem {
    @Id
    @GeneratedValue
    private Long problemId;
    private String title;
    @Column(length = 2000)
    private String description;
    @Column(length = 1000)
    private String restriction;
    @Column(length = 1000)
    private String inputOutputExample;
    @Enumerated(EnumType.STRING)
    private ProblemRank problemRank;

    public Problem() {

    }

    @Builder
    public Problem(Long problemId, String title, String description, String restriction, String inputOutputExample, ProblemRank problemRank) {
        this.problemId = problemId;
        this.title = title;
        this.description = description;
        this.restriction = restriction;
        this.inputOutputExample = inputOutputExample;
        this.problemRank = problemRank;
    }
}