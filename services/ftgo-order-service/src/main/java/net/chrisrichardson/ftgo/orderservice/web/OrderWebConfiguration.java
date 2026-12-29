package net.chrisrichardson.ftgo.orderservice.web;

import net.chrisrichardson.ftgo.common.CommonJsonMapperInitializer;
import tools.jackson.databind.json.JsonMapper;
import net.chrisrichardson.ftgo.orderservice.domain.OrderServiceWithRepositoriesConfiguration;
import org.springframework.context.annotation.*;

@Configuration
@ComponentScan
@Import(OrderServiceWithRepositoriesConfiguration.class)
public class OrderWebConfiguration {

  @Bean
  @Primary
  public JsonMapper objectMapper() { // Spring looks for a JsonMapper, not for an ObjectMapper
    return CommonJsonMapperInitializer.registerMoneyModule();
  }

}
