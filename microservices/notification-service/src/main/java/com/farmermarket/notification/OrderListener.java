package com.farmermarket.notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component public class OrderListener {
 private static final Logger log=LoggerFactory.getLogger(OrderListener.class);
 @KafkaListener(topics="order-events")
 public void listen(String event){log.info("Demo notification received: {}",event);}
}