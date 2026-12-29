package net.chrisrichardson.ftgo.common;

import io.eventuate.common.json.mapper.JSonMapper;
import jakarta.annotation.PostConstruct;
import tools.jackson.databind.json.JsonMapper;

public class CommonJsonMapperInitializer {

  @PostConstruct
  public void initialize() {
    registerMoneyModule();
  }

  /**
   * A Jackson 3 mapper cannot be changed, so this puts a new one into JSonMapper.
   * Use the returned mapper: a reference that was taken before does not know Money.
   */
  public static synchronized JsonMapper registerMoneyModule() {
    JsonMapper mapper = ((JsonMapper) JSonMapper.objectMapper).rebuild().addModule(new MoneyModule()).build();
    JSonMapper.objectMapper = mapper;
    return mapper;
  }
}
