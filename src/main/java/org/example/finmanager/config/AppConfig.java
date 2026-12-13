package org.example.finmanager.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Общие бины приложения. */
@Configuration
public class AppConfig {

  /** Имя бина Jackson 2, который читает и пишет только файлы кошельков. */
  public static final String WALLET_FILE_OBJECT_MAPPER = "walletFileObjectMapper";

  /**
   * Jackson 2 для файлов кошельков: неизвестные поля игнорируются, чтобы новые файлы читались.
   * HTTP использует Jackson 3 из Spring Boot, этот бин ему не нужен.
   */
  @Bean(WALLET_FILE_OBJECT_MAPPER)
  public ObjectMapper walletFileObjectMapper() {
    return new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
  }

  /** Источник текущего времени; в тестах подменяется на фиксированный. */
  @Bean
  public Clock clock() {
    return Clock.systemDefaultZone();
  }
}
