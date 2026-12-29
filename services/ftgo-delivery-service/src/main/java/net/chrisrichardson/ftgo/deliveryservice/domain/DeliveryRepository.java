package net.chrisrichardson.ftgo.deliveryservice.domain;

import net.chrisrichardson.ftgo.deliveryservice.api.web.DeliveryState;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface DeliveryRepository extends CrudRepository<Delivery, Long> {

  List<Delivery> findByAssignedCourierOrderByIdDesc(Long courierId);

  /** With PENDING: the restaurant has accepted the ticket, but no courier was available. */
  List<Delivery> findByStateAndReadyByIsNotNullOrderByReadyBy(DeliveryState state);
}
