package com.placesmart.placesmart.service;

import com.placesmart.placesmart.model.JobPost;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter @AllArgsConstructor
public class JobMatch {
    private final JobPost job;
    private final int score;
    private final boolean eligible;
    private final boolean applied;
    private final List<String> missing;     // required skills the student lacks
    private final List<String> blockers;    // human-readable reasons the student cannot apply
    private final boolean open;             // active and before deadline
}
