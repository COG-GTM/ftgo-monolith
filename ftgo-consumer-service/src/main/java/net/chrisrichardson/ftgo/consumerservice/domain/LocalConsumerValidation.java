package net.chrisrichardson.ftgo.consumerservice.domain;

import net.chrisrichardson.ftgo.common.Money;
import net.chrisrichardson.ftgo.consumerservice.api.ConsumerValidation;
import org.springframework.transaction.annotation.Transactional;

public class LocalConsumerValidation implements ConsumerValidation {

  private final ConsumerRepository consumerRepository;

  public LocalConsumerValidation(ConsumerRepository consumerRepository) {
    this.consumerRepository = consumerRepository;
  }

  @Override
  @Transactional
  public void validateOrderForConsumer(long consumerId, Money orderTotal) {
    consumerRepository.findById(consumerId)
            .orElseThrow(ConsumerNotFoundException::new)
            .validateOrderByConsumer(orderTotal);
  }
}
