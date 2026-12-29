package net.chrisrichardson.ftgo.deliveryservice.web;

import net.chrisrichardson.ftgo.common.Address;
import net.chrisrichardson.ftgo.deliveryservice.api.web.CourierAvailability;
import net.chrisrichardson.ftgo.deliveryservice.api.web.DeliveryState;
import net.chrisrichardson.ftgo.deliveryservice.domain.Delivery;
import net.chrisrichardson.ftgo.deliveryservice.domain.DeliveryService;
import net.chrisrichardson.ftgo.security.CurrentUser;
import net.chrisrichardson.ftgo.deliveryservice.api.web.DeliveryStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
public class DeliveryServiceController {

  public record MyCourier(boolean available, List<MyDelivery> deliveries) {
  }

  public record MyDelivery(long id, DeliveryState state, LocalDateTime readyBy,
                           Address pickupAddress, Address deliveryAddress) {
  }

  private DeliveryService deliveryService;
  private CurrentUser currentUser;

  public DeliveryServiceController(DeliveryService deliveryService, CurrentUser currentUser) {
    this.currentUser = currentUser;
    this.deliveryService = deliveryService;
  }

  // "me" and not an id: then nobody can send the id of another courier

  @RequestMapping(path="/couriers/me", method= RequestMethod.GET)
  @PreAuthorize("hasRole('courier')")
  public MyCourier getMe() {
    return deliveryService.findCourierOf(currentUser.getId())
            .map(courier -> new MyCourier(courier.isAvailable(),
                    deliveryService.findDeliveriesOf(courier).stream().map(this::makeMyDelivery).toList()))
            .orElseGet(() -> new MyCourier(false, List.of()));
  }

  @RequestMapping(path="/couriers/me/availability", method= RequestMethod.POST)
  @PreAuthorize("hasRole('courier')")
  public void updateMyAvailability(@RequestBody CourierAvailability availability) {
    deliveryService.updateAvailability(currentUser.getId(), availability.isAvailable());
  }

  private MyDelivery makeMyDelivery(Delivery delivery) {
    return new MyDelivery(delivery.getId(), delivery.getState(), delivery.getReadyBy(),
            delivery.getPickupAddress(), delivery.getDeliveryAddress());
  }

  @RequestMapping(path="/deliveries/{deliveryId}", method= RequestMethod.GET)
  @PreAuthorize("hasRole('courier')")
  public ResponseEntity<DeliveryStatus> getDeliveryStatus(@PathVariable long deliveryId) {
    return deliveryService.getDeliveryInfo(deliveryId).map(ds -> new ResponseEntity<>(ds, HttpStatus.OK)).orElseGet(() -> new ResponseEntity<>(HttpStatus.NOT_FOUND));
  }


}
