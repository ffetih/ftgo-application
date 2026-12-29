package net.chrisrichardson.ftgo.deliveryservice.domain;

import org.springframework.beans.factory.annotation.Autowired;

import jakarta.persistence.EntityManager;
import java.util.concurrent.ThreadLocalRandom;

public class CustomCourierRepositoryImpl implements CustomCourierRepository {

  @Autowired
  private EntityManager entityManager;

//  @Override
//  public List<Courier> findAllAvailable() {
//    return entityManager.createQuery("").getResultList();
//  }

  @Override
  public Courier findOrCreateCourier(long courierId) {
    Courier courier = entityManager.find(Courier.class, courierId);
    if (courier == null) {
      courier = Courier.create(courierId);
      entityManager.persist(courier);
    }
    return courier;
  }

  @Override
  public Courier findOrCreateCourierOf(String userId) {
    return entityManager.createQuery("SELECT c FROM Courier c WHERE c.userId = :userId", Courier.class)
            .setParameter("userId", userId)
            .getResultStream().findFirst()
            .orElseGet(() -> {
              Courier courier = Courier.create(newId(), userId);
              entityManager.persist(courier);
              return courier;
            });
  }

  // below 2^53, a larger number is not exact in JavaScript
  private static long newId() {
    return ThreadLocalRandom.current().nextLong(1, 1L << 53);
  }
}
