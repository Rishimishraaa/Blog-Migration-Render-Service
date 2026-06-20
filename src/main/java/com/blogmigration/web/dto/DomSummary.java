package com.blogmigration.web.dto;

import java.util.List;
import java.util.Map;

/**
 * Aggregated DOM statistics collected during page inspection.
 */
public class DomSummary {

    private int totalElements;
    private List<String> uniqueClasses;
    private List<String> uniqueIds;
    private Map<String, Integer> tagDistribution;

    public int getTotalElements() {
        return totalElements;
    }

    public void setTotalElements(int totalElements) {
        this.totalElements = totalElements;
    }

    public List<String> getUniqueClasses() {
        return uniqueClasses;
    }

    public void setUniqueClasses(List<String> uniqueClasses) {
        this.uniqueClasses = uniqueClasses;
    }

    public List<String> getUniqueIds() {
        return uniqueIds;
    }

    public void setUniqueIds(List<String> uniqueIds) {
        this.uniqueIds = uniqueIds;
    }

    public Map<String, Integer> getTagDistribution() {
        return tagDistribution;
    }

    public void setTagDistribution(Map<String, Integer> tagDistribution) {
        this.tagDistribution = tagDistribution;
    }
}
