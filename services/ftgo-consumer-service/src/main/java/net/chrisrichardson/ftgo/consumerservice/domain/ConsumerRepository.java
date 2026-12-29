package net.chrisrichardson.ftgo.consumerservice.domain;

import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface ConsumerRepository extends CrudRepository<Consumer, Long> {

  List<Consumer> findByUserId(String userId);
}
