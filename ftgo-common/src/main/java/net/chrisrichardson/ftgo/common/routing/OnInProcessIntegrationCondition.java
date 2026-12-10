package net.chrisrichardson.ftgo.common.routing;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

import java.util.Map;

public class OnInProcessIntegrationCondition implements Condition {

  @Override
  public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
    Map<String, Object> attrs = metadata.getAnnotationAttributes(ConditionalOnInProcessIntegration.class.getName());
    if (attrs == null) {
      return false;
    }
    String contextName = (String) attrs.get("value");
    String raw = context.getEnvironment().getProperty("ftgo.integration." + contextName);
    if (raw == null || raw.trim().isEmpty()) {
      return true;
    }
    String normalized = raw.trim().replace("-", "").replace("_", "");
    return "inprocess".equalsIgnoreCase(normalized);
  }
}
