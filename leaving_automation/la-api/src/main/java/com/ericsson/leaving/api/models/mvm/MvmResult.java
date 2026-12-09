package com.ericsson.leaving.api.models.mvm;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public class MvmResult {
    @JsonProperty("MDP")
    private List<MvmMDP> mdpResults;
    @JsonProperty("SIMONLY")
    private List<MvmSO> simResults;

    public List<MvmMDP> getMdpResults() {
        return mdpResults;
    }

    public void setMdpResults(List<MvmMDP> mdpResults) {
        this.mdpResults = mdpResults;
    }

    public List<MvmSO> getSimResults() {
        return simResults;
    }

    public void setSimResults(List<MvmSO> simResults) {
        this.simResults = simResults;
    }
}
