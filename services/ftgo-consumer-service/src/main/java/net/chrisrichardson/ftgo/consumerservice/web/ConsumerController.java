package net.chrisrichardson.ftgo.consumerservice.web;

import io.eventuate.tram.events.publisher.ResultWithEvents;
import jakarta.validation.Valid;
import net.chrisrichardson.ftgo.common.PersonName;
import net.chrisrichardson.ftgo.consumerservice.domain.Consumer;
import net.chrisrichardson.ftgo.consumerservice.domain.ConsumerService;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping(path="/consumers")
public class ConsumerController {

  public record MyConsumer(long consumerId, PersonName name) {
  }

  private ConsumerService consumerService;
  private CurrentUser currentUser;

  public ConsumerController(ConsumerService consumerService, CurrentUser currentUser) {
    this.consumerService = consumerService;
    this.currentUser = currentUser;
  }

  @RequestMapping(method= RequestMethod.POST)
  public CreateConsumerResponse create(@Valid @RequestBody CreateConsumerRequest request) {
    ResultWithEvents<Consumer> result = consumerService.create(request.getName(), currentUser.getId());
    return new CreateConsumerResponse(result.result.getId());
  }

  /** Only the consumers of the user who asks. */
  @RequestMapping(method= RequestMethod.GET)
  public List<MyConsumer> getMine() {
    return consumerService.findByUserId(currentUser.getId()).stream()
            .map(consumer -> new MyConsumer(consumer.getId(), consumer.getName())).toList();
  }

  @RequestMapping(method= RequestMethod.GET,  path="/{consumerId}")
  public ResponseEntity<GetConsumerResponse> get(@PathVariable long consumerId) {
    return consumerService.findById(consumerId)
            .map(consumer -> {
              currentUser.mustBe(consumer.getUserId());
              return new ResponseEntity<>(new GetConsumerResponse(consumer.getName()), HttpStatus.OK);
            })
            .orElseGet(() -> new ResponseEntity<>(HttpStatus.NOT_FOUND));
  }
}
