package net.chrisrichardson.ftgo.restaurantservice;

import net.chrisrichardson.eventstore.examples.customersandorders.commonswagger.CommonSwaggerConfiguration;
import net.chrisrichardson.ftgo.common.CommonJsonMapperInitializer;
import tools.jackson.databind.json.JsonMapper;
import io.eventuate.tram.spring.jdbckafka.TramJdbcKafkaConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

@SpringBootApplication
@Import({TramJdbcKafkaConfiguration.class, CommonSwaggerConfiguration.class})
public class RestaurantServiceMain {

  @Bean
  @Primary // conflicts with _halObjectMapper
  public JsonMapper objectMapper() { // Spring looks for a JsonMapper, not for an ObjectMapper
    return CommonJsonMapperInitializer.registerMoneyModule();
  }

  public static void main(String[] args) {
    SpringApplication.run(RestaurantServiceMain.class, args);
  }

}
