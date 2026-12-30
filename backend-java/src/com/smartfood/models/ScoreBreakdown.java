package com.smartfood.models;

public class ScoreBreakdown {
    public double priorityScore;
    public double quantityFit;
    public double closenessScore;
    public double finalScore;

    public ScoreBreakdown(double priorityScore, double quantityFit, double closenessScore, double finalScore) {
        this.priorityScore = priorityScore;
        this.quantityFit = quantityFit;
        this.closenessScore = closenessScore;
        this.finalScore = finalScore;
    }
}
