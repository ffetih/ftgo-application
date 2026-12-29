package net.chrisrichardson.ftgo.restaurantservice.domain;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RestaurantRepository extends CrudRepository<Restaurant, Long> {

  // "join fetch": one query for the restaurants and their menus, not one more for every restaurant

  @Query("select r from Restaurant r left join fetch r.menu.menuItems where r.id = :id")
  Optional<Restaurant> findWithMenu(@Param("id") long id);

  @Query("select r from Restaurant r left join fetch r.menu.menuItems order by r.id")
  List<Restaurant> findAllWithMenu();

  @Query("select r from Restaurant r left join fetch r.menu.menuItems where r.userId = :userId order by r.id")
  List<Restaurant> findByOwnerWithMenu(@Param("userId") String userId);
}
