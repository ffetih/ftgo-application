package net.chrisrichardson.ftgo.consumerservice.web;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.springmvc.OpenApiValidationFilter;
import com.atlassian.oai.validator.springmvc.OpenApiValidationInterceptor;
import com.atlassian.oai.validator.springmvc.SpringMVCLevelResolverFactory;
import net.chrisrichardson.ftgo.common.CommonJsonMapperInitializer;
import net.chrisrichardson.ftgo.common.PersonName;
import net.chrisrichardson.ftgo.consumerservice.domain.Consumer;
import net.chrisrichardson.ftgo.consumerservice.domain.ConsumerService;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.web.servlet.setup.StandaloneMockMvcBuilder;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.Optional;

import static io.restassured.module.mockmvc.RestAssuredMockMvc.given;
import static org.mockito.Mockito.mock;

public class ConsumerControllerTest {

  private ConsumerController consumerController;
  private ConsumerService consumerService;
  private Consumer consumer;

  @BeforeEach
  public void setUp() {
    consumerService = mock(ConsumerService.class);
    consumerController = new ConsumerController(consumerService, mock(CurrentUser.class));
    consumer = new Consumer(new PersonName("x", "y"), "alice");
  }

  @Test
  public void shouldGetConsumer() throws IOException {
    Mockito.when(consumerService.findById(1)).thenReturn(Optional.of(consumer));
    given().
            standaloneSetup(configureControllers(consumerController)).
            when().
            get("/consumers/1").
            then().
            statusCode(200)
    ;

  }

  @Test
  public void shouldRejectConsumerWithoutLastName() {
    given().
            standaloneSetup(MockMvcBuilders.standaloneSetup(consumerController)).
            contentType("application/json").
            body("{\"name\": {\"firstName\": \"John\"}}").
            when().
            post("/consumers").
            then().
            statusCode(400)
    ;
    Mockito.verifyNoInteractions(consumerService);
  }

  private StandaloneMockMvcBuilder configureControllers(Object... controllers) throws IOException {
    JacksonJsonHttpMessageConverter converter = new JacksonJsonHttpMessageConverter(CommonJsonMapperInitializer.registerMoneyModule());

    ClassPathResource swaggerResource = new ClassPathResource("ftgo-consumer-service-swagger.json");

    String specification = StreamUtils.copyToString(swaggerResource.getInputStream(), Charset.forName("UTF-8"));

    OpenApiInteractionValidator validator = OpenApiInteractionValidator
            .createForInlineApiSpecification(specification)
            .withLevelResolver(SpringMVCLevelResolverFactory.create())
            .build();

    OpenApiValidationInterceptor validationInterceptor = new OpenApiValidationInterceptor(validator);

    OpenApiValidationFilter openApiValidationFilter = new OpenApiValidationFilter(
            true, // enable request validation
            true  // enable response validation
    );

    return MockMvcBuilders.standaloneSetup(controllers)
            .setMessageConverters(converter)
            .addFilters(openApiValidationFilter)
            .addInterceptors(validationInterceptor);
  }

}