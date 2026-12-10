package net.chrisrichardson.ftgo.consumerservice.domain;

import net.chrisrichardson.ftgo.common.CommonConfiguration;
import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@EntityScan(basePackageClasses = Consumer.class)
@EnableJpaRepositories(basePackageClasses = ConsumerRepository.class)
@Import(CommonConfiguration.class)
public class ConsumerConfiguration {

  @Bean
  public ConsumerService consumerService() {
    return new ConsumerService();
  }

  @Bean
  @ConditionalOnProperty(prefix = "ftgo.integration", name = "consumer", havingValue = "in-process", matchIfMissing = true)
  public ConsumerValidation consumerValidation(ConsumerRepository consumerRepository) {
    return new LocalConsumerValidation(consumerRepository);
  }
}
