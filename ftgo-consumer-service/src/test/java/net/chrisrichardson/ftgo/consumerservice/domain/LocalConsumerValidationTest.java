package net.chrisrichardson.ftgo.consumerservice.domain;

import net.chrisrichardson.ftgo.common.Money;
import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import org.junit.Test;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class LocalConsumerValidationTest {

  private final ConsumerRepository repository = mock(ConsumerRepository.class);
  private final ConsumerValidation validation = new LocalConsumerValidation(repository);

  @Test
  public void validatesOrderTotalWithTheRequestedConsumer() {
    Consumer consumer = mock(Consumer.class);
    Money orderTotal = new Money("12.34");
    when(repository.findById(42L)).thenReturn(Optional.of(consumer));

    validation.validateOrderForConsumer(42L, orderTotal);

    verify(consumer).validateOrderByConsumer(orderTotal);
  }

  @Test(expected = ConsumerNotFoundException.class)
  public void rejectsOrdersForUnknownConsumers() {
    when(repository.findById(42L)).thenReturn(Optional.empty());

    validation.validateOrderForConsumer(42L, new Money("12.34"));
  }
}
