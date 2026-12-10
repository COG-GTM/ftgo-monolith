package net.chrisrichardson.ftgo.restaurantservice.domain;

import net.chrisrichardson.ftgo.common.routing.ConditionalOnInProcessIntegration;
import net.chrisrichardson.ftgo.domain.DomainConfiguration;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@Import(DomainConfiguration.class)
@EnableJpaRepositories
public class RestaurantServiceDomainConfiguration {

  @Bean
  @ConditionalOnInProcessIntegration("restaurant")
  public RestaurantCatalog restaurantCatalog(RestaurantRepository restaurantRepository) {
    return new LocalRestaurantCatalog(restaurantRepository);
  }

  @Bean
  public RestaurantService restaurantService() {
    return new RestaurantService();
  }
}
