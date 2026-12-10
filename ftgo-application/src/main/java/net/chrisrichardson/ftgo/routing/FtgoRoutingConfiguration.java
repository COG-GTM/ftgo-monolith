package net.chrisrichardson.ftgo.routing;

import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierAssignment;
import net.chrisrichardson.ftgo.courierservice.api.delivery.CourierDeliveryReader;
import net.chrisrichardson.ftgo.restaurantservice.catalog.RestaurantCatalog;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
@EnableConfigurationProperties(FtgoRoutingProperties.class)
public class FtgoRoutingConfiguration {

  @Bean
  public static FtgoRoutingBeanFactoryPostProcessor ftgoRoutingBeanFactoryPostProcessor() {
    return new FtgoRoutingBeanFactoryPostProcessor();
  }

  @Bean
  public FtgoRoutingValidator ftgoRoutingValidator() {
    return new FtgoRoutingValidator();
  }

  @Bean
  public InitializingBean ftgoRoutingAdapterVerifier(
          FtgoRoutingProperties properties,
          FtgoRoutingValidator validator,
          ObjectProvider<ConsumerValidation> consumerValidation,
          ObjectProvider<RestaurantCatalog> restaurantCatalog,
          ObjectProvider<CourierAssignment> courierAssignment,
          ObjectProvider<CourierDeliveryReader> courierDeliveryReader) {
    return () -> validator.validateAdapters(
            properties,
            consumerValidation.getIfAvailable(),
            restaurantCatalog.getIfAvailable(),
            courierAssignment.getIfAvailable(),
            courierDeliveryReader.getIfAvailable());
  }

  public static class FtgoRoutingBeanFactoryPostProcessor implements BeanFactoryPostProcessor, EnvironmentAware {

    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
      this.environment = environment;
    }

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
      FtgoRoutingProperties properties = Binder.get(environment)
              .bind("ftgo", FtgoRoutingProperties.class)
              .orElseGet(FtgoRoutingProperties::new);

      FtgoRoutingValidator validator = new FtgoRoutingValidator();
      validator.validateConsistency(properties);

      FtgoRoutingProperties.Integration integration = properties.getIntegration();
      requireBeanIfRemote(beanFactory, "consumer", "ConsumerValidation",
              integration.getConsumer(), ConsumerValidation.class);
      requireBeanIfRemote(beanFactory, "restaurant", "RestaurantCatalog",
              integration.getRestaurant(), RestaurantCatalog.class);
      requireBeanIfRemote(beanFactory, "courier", "CourierAssignment",
              integration.getCourier(), CourierAssignment.class);
      requireBeanIfRemote(beanFactory, "courier", "CourierDeliveryReader",
              integration.getCourier(), CourierDeliveryReader.class);
    }

    private void requireBeanIfRemote(ConfigurableListableBeanFactory beanFactory,
                                     String context, String portName,
                                     IntegrationMode mode, Class<?> portType) {
      if (mode == IntegrationMode.REMOTE
              && beanFactory.getBeanNamesForType(portType, true, false).length == 0) {
        throw new IllegalStateException(
                "No remote adapter registered for " + context + ": ftgo.integration." + context + "=remote requires "
                        + "a remote " + portName + " adapter (monolith currently provides only in-process adapters)");
      }
    }
  }
}
