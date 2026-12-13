package com.portfolio.screening;

public class RuleResult {
    private final boolean passed;
    private final String ruleName;
    private final String reason;

    public RuleResult(boolean passed, String ruleName, String reason){
        this.passed = passed;
        this.ruleName = ruleName;
        this.reason = reason;
    }

    public boolean isPassed(){
        return passed;
    }

    public String getRuleName(){
        return ruleName;
    }

    public String getReason(){
        return reason;
    }
}