package net.chrisrichardson.ftgo.kitchenservice.domain;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TicketRepository extends CrudRepository<Ticket, Long> {

  @Query("""
          select t from Ticket t left join fetch t.lineItems
          where t.restaurantId in (select r.id from Restaurant r where r.userId = :userId)
          order by t.id desc""")
  List<Ticket> findByOwnerWithLineItems(@Param("userId") String userId);

  @Query("select r.userId from Restaurant r, Ticket t where t.id = :ticketId and r.id = t.restaurantId")
  Optional<String> findOwner(@Param("ticketId") long ticketId);
}
