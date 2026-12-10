package net.chrisrichardson.ftgo.consumerservice.api;

import net.chrisrichardson.ftgo.common.Money;

public interface ConsumerValidation {
  void validateOrderForConsumer(long consumerId, Money orderTotal);
}
