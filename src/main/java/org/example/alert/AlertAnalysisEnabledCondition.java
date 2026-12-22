package org.example.alert;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

public class AlertAnalysisEnabledCondition implements Condition {

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        return context.getEnvironment().getProperty("alerting.enabled", Boolean.class, false)
                && context.getEnvironment().getProperty("alerting.analysis.enabled", Boolean.class, false);
    }
}
