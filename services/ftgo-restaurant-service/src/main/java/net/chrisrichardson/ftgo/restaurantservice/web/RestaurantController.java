package net.chrisrichardson.ftgo.restaurantservice.web;

import jakarta.validation.Valid;
import net.chrisrichardson.ftgo.restaurantservice.domain.Restaurant;
import net.chrisrichardson.ftgo.restaurantservice.domain.RestaurantService;
import net.chrisrichardson.ftgo.restaurantservice.domain.CreateRestaurantRequest;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(path = "/restaurants")
public class RestaurantController {

  @Autowired
  private RestaurantService restaurantService;

  @Autowired
  private CurrentUser currentUser;

  @RequestMapping(method = RequestMethod.POST)
  @PreAuthorize("hasRole('restaurant')")
  public CreateRestaurantResponse create(@Valid @RequestBody CreateRestaurantRequest request) {
    Restaurant r = restaurantService.create(request, currentUser.getId());
    return new CreateRestaurantResponse(r.getId());
  }

  @RequestMapping(method = RequestMethod.GET)
  public List<GetRestaurantResponse> getAll(@RequestParam(defaultValue = "false") boolean mine) {
    List<Restaurant> restaurants = mine ? restaurantService.findByOwner(currentUser.getId()) : restaurantService.findAll();
    return restaurants.stream().map(this::makeGetRestaurantResponse).toList();
  }

  @RequestMapping(method = RequestMethod.GET, path = "/{restaurantId}")
  public ResponseEntity<GetRestaurantResponse> get(@PathVariable long restaurantId) {
    return restaurantService.findById(restaurantId)
            .map(r -> new ResponseEntity<>(makeGetRestaurantResponse(r), HttpStatus.OK))
            .orElseGet(() -> new ResponseEntity<>(HttpStatus.NOT_FOUND));
  }

  private GetRestaurantResponse makeGetRestaurantResponse(Restaurant r) {
    return new GetRestaurantResponse(r.getId(), r.getName(), r.getMenu());
  }


}
