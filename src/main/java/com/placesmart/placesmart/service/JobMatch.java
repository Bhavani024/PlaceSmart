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
    private final List<String> missing;
}