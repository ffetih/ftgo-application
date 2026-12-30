package net.chrisrichardson.ftgo.restaurantservice.web;

import net.chrisrichardson.ftgo.common.CommonJsonMapperInitializer;
import net.chrisrichardson.ftgo.restaurantservice.domain.Restaurant;
import net.chrisrichardson.ftgo.restaurantservice.domain.RestaurantService;
import net.chrisrichardson.ftgo.security.CurrentUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class RestaurantControllerTest {

  private static final String ADDRESS = """
          {"street1": "1 Main Street", "city": "Oakland", "state": "CA", "zip": "94611"}""";
  private static final String SOUP = """
          {"id": "1", "name": "Soup", "price": "4.10"}""";

  @Mock
  private RestaurantService restaurantService;

  @Mock
  private CurrentUser currentUser;

  @InjectMocks
  private RestaurantController restaurantController;

  @Test
  public void shouldCreateRestaurant() throws Exception {
    Restaurant restaurant = new Restaurant("Ajanta", null, "rita");
    restaurant.setId(1L);
    when(restaurantService.create(any(), any())).thenReturn(restaurant);

    create(ADDRESS, SOUP, 200);
  }

  @Test
  public void shouldRejectMenuItemWithoutPrice() throws Exception {
    shouldReject(ADDRESS, """
            {"id": "1", "name": "Soup"}""");
  }

  @Test
  public void shouldRejectPriceThatIsNotANumber() throws Exception {
    shouldReject(ADDRESS, """
            {"id": "1", "name": "Soup", "price": "cheap"}""");
  }

  @Test
  public void shouldRejectNegativePrice() throws Exception {
    shouldReject(ADDRESS, """
            {"id": "1", "name": "Soup", "price": "-4.10"}""");
  }

  @Test
  public void shouldRejectEmptyMenu() throws Exception {
    shouldReject(ADDRESS, "");
  }

  @Test
  public void shouldRejectRestaurantWithoutAddress() throws Exception {
    shouldReject("null", SOUP);
  }

  private void shouldReject(String address, String menuItems) throws Exception {
    create(address, menuItems, 400);
    verifyNoInteractions(restaurantService);
  }

  private void create(String address, String menuItems, int expectedStatus) throws Exception {
    MockMvcBuilders.standaloneSetup(restaurantController)
            .setMessageConverters(new JacksonJsonHttpMessageConverter(CommonJsonMapperInitializer.registerMoneyModule()))
            .build()
            .perform(post("/restaurants").contentType(MediaType.APPLICATION_JSON).content("""
                    {"name": "Ajanta", "address": %s, "menu": {"menuItems": [%s]}}""".formatted(address, menuItems)))
            .andExpect(status().is(expectedStatus));
  }

}
