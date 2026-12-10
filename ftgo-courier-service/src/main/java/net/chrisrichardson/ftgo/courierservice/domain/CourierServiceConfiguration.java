package net.chrisrichardson.ftgo.courierservice.domain;

import net.chrisrichardson.ftgo.common.routing.ConditionalOnInProcessIntegration;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierDeliveryReader;
import net.chrisrichardson.ftgo.domain.CourierRepository;
import net.chrisrichardson.ftgo.domain.DomainConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration
@Import(DomainConfiguration.class)
public class CourierServiceConfiguration {

  @Bean
  public CourierService courierService(CourierRepository courierRepository) {
    return new CourierService(courierRepository);
  }

  @Bean
  @ConditionalOnInProcessIntegration("courier")
  public CourierAssignment courierAssignment(CourierRepository courierRepository) {
    return new LocalCourierAssignment(courierRepository, new DistanceOptimizedCourierAssignmentStrategy());
  }

  @Bean
  @ConditionalOnInProcessIntegration("courier")
  public CourierDeliveryReader courierDeliveryReader(CourierRepository courierRepository) {
    return new LocalCourierDeliveryReader(courierRepository);
  }

}
