# Modernization notes

One thing changes per step. After each step `scripts/test-all.sh` must run the same tests as the baseline.

| Step | Status | Tag |
|---|---|---|
| 0. Baseline: Gradle, Java 8, Spring Boot 2.2 | done | `baseline-green` |
| 1. Gradle to Maven | done | `maven-only` |
| 2. Spring Boot 2.2 to 2.7, still Java 8 | done | `boot-2.7` |
| 3. Java 8 to 17 | done | `java-17` |
| 4. Spring Boot 3, `javax` to `jakarta`, Sleuth to Micrometer Tracing | done | `boot-3.5` |
| 5. Java 25 | | |
| 5b. Login with Keycloak | | |
| 6. Spring Boot 4 | | |

## Problems found in the application

Not caused by the upgrade. Not fixed yet, unless it says so.

1. **`delivery-service` stops listening after one bad message.** An order for an unknown restaurant
   throws an exception and the consumer terminates. The health endpoint still returns 200.
2. **`delivery-service` calls itself `ftgo-order-service`** in logs and Zipkin (`spring.application.name`).
   Fixed in step 5.
3. **`consumer-service` has no Zipkin address** in `docker-compose.yml`, so its traces are lost. Fixed in step 5:
   all 8 services send traces.
4. **No authentication.** Anyone can read the orders of any customer by sending a `consumerId`.
5. **`kubernetes-deploy-all.sh` reads `cdc-services/`, but the folder is `cdc-service/`.**
   The CDC service is not deployed, so sagas would never move forward.

## Written is not the same as real

- `gradle.properties` said Spring Boot 2.2.6, the services ran 2.2.5. A BOM changed the version.
- The project is "Java 8", but the Docker image runs Java 17.

## Step 2: Spring Boot 2.2 to 2.7

| Library | Before | After |
|---|---|---|
| Spring Boot | 2.2.5 | 2.7.18 |
| Spring Cloud | Sleuth 2.2.2, Contract 2.2.0 | 2021.0.9 (one BOM for both) |
| Eventuate platform | 2022.0 | 2023.1 |

How the versions were chosen: last 2.7 release first, then what its BOM manages, then the matching
Spring Cloud release train. For Eventuate: the release that was itself built with Boot 2.7.

What broke:

- **`spring-cloud-starter-zipkin` is gone in Sleuth 3.** It only combined two libraries.
  Use `spring-cloud-sleuth-zipkin` next to `spring-cloud-starter-sleuth`.
- **`TRACING_FILTER_ORDER` moved** from `TraceWebServletAutoConfiguration` to `SleuthWebProperties`.
  Same value, so the filter order did not change.
- **A dead Maven repository.** Spring Cloud Contract 3.1 still lists `maven.restlet.org`. It now redirects
  to a company web site, so Maven saved HTML pages as `.pom` files. The root POM points that
  repository id to Maven Central.
  Security lesson: whoever owns an old repository address can put files into your build.

- **Springfox does not start on Boot 2.6+** (`documentationPluginsBootstrapper`, NullPointerException).
  Its last release is from 2020. Replaced with springdoc 1.8.0, which was built with Boot 2.7.18.
  The UI address is the same, the JSON moved to `/v3/api-docs`.
- **JUnit 4 needs `junit-vintage-engine`** since Boot 2.4. Without it old tests may be skipped silently,
  so always check the test count, not only the build result.
- **Mockito 4 removed `Matchers`** (now `ArgumentMatchers`). REST Assured: two generations became one.
- **gRPC and Netty must match.** gRPC 1.47 needs Netty 4.1.72, Boot brings 4.1.101. Upgraded gRPC to 1.60.
  Lesson: before removing a pinned version, find out why it was pinned.
- **Messaging contracts need a `name`.** Contract 3 saves an unnamed contract under a number,
  but the generated test looks for it by name.
- **A contract had invalid JSON** (missing `}`). The old parser accepted it.
- **The outbox table changed.** Eventuate 2023.1 writes to a new column, `message.message_partition`.
  Here the database is created from scratch. In production, run this before deploying the new version:
  `ALTER TABLE message ADD COLUMN message_partition SMALLINT;`
- **Microservice canvas is switched off until Boot 3.** At startup it reads every controller and fails on the ones
  springdoc adds. Fixed in 0.14, which needs Boot 3 and Java 17. Only `/canvas.*` on `order-service` is missing.
- **Saga test stubs need one more import.** `SagaParticipantStubManagerConfiguration` (sagas 0.23) needs a
  `CommandReplyProducer` but does not import it. The order component test imports
  `TramCommandReplyProducerConfiguration` itself. The services are not affected.
- **A trailing comma in a contract.** The JSON in `OrderCreatedEvent.groovy` had `"zip" : "94612", }`.
  The old Contract version accepted it, the new one does not.

### Tests were green, but four services did not start: old JAXB

`order`, `delivery`, `kitchen` and `restaurant` stopped at startup:

    InaccessibleObjectException: Unable to make ... ClassLoader.defineClass(...) accessible:
    module java.base does not "opens java.lang"

- **Which services:** the ones that use `ftgo-common-jpa`. It contains an `orm.xml`, and Hibernate reads it with JAXB.
- **Cause:** `ftgo-common` pinned `jaxb-impl` 2.2.11. It opens JDK internals by reflection. Java 17 forbids that.
- **Why the tests missed it:** they run on Java 8, the Docker image runs Java 17.
- **Fix:** remove the pinned JAXB libraries and use `jaxb-runtime`, with the version Spring Boot manages (2.3.9).

Lessons:

1. Run the tests on the Java version that production uses.
2. "Java 8" in the build file says nothing about the Java version that runs.
3. When you see `InaccessibleObjectException`, look for an old library first. `--add-opens` only hides the problem.
4. Before a Java upgrade, search the build files for pinned `jaxb`, `cglib`, `javassist` and `asm` versions.

### Result

| Check | Result |
|---|---|
| Unit, integration and contract tests | 65 of 65 |
| End-to-end tests | 3 of 3 |
| Component tests | 2 of 2, plus 2 Cucumber scenarios (12 steps) |
| Services that start and are healthy | 8 of 8 |

Same 70 test names as the baseline: none missing, none new, none broken.

What we learned: each level found problems that the level before could not see.

1. Compiling found removed and moved classes.
2. Unit tests found Springfox and Mockito problems.
3. Contract tests found invalid JSON and the gRPC and Netty mismatch.
4. Only starting the containers found the JAXB and canvas problems.
5. Only the component test found the missing import in the saga test library.

## Step 3: Java 8 to 17

One line in the root POM: `maven.compiler.release` is 17. Unlike `source` and `target`, `release` also stops
the code from using JDK classes that do not exist in that version.

The services already ran on Java 17 inside Docker, so only the build and the tests were new.

What broke:

- **Cucumber 1.2.5 does not work on Java 17.** It contains an old XStream that opens the private field
  `TreeMap.comparator`. Java 17 forbids that (`InaccessibleObjectException`), the same kind of error as JAXB in step 2.
  Upgraded to Cucumber 7.34.9 instead of opening the module with `--add-opens`.
- **New Cucumber reads step texts differently.** A plain text is a Cucumber expression, a text with `^` and `$`
  is a regular expression. The class that starts Spring needs `@CucumberContextConfiguration`.

Our own mistake: `compare_tests.py` skipped every Cucumber scenario, so it printed `broken=0` while the scenarios
failed. Only the Maven exit code showed the problem. The two scenarios are now part of the baseline: 72 tests.

## Step 4: Spring Boot 2.7 to 3.5

| Library | Before | After |
|---|---|---|
| Spring Boot | 2.7.18 | 3.5.16 |
| Spring Cloud | 2021.0.9 | 2025.0.3 |
| Eventuate platform | 2023.1 | 2026.0 |
| springdoc | 1.8.0 | 2.10.3 |
| gRPC | 1.60.0 | 1.82.4 |

### javax to jakarta with a Maven profile

The Apache Tomcat migration tool changes our own sources, in place, before anything is compiled:

    mvn -N -Djakarta.migrate initialize

Result: 78 imports in 29 files, in a commit of their own, so the manual changes stay easy to review.

- **It knows which packages moved.** `javax.persistence` changes, `javax.sql` belongs to the JDK and stays.
  A simple search and replace would break that.
- **Use the profile `EE` of the tool.** Its default profile does not change `javax.validation`.
- **Keep it away from `pom.xml`.** It also changes XML files and would create artifact names that do not exist.
- **It can run again.** Files that are already changed stay the same.
- **When a library has no jakarta version,** the same tool can convert its jar in every build. We did not need that.

The jakarta API alone is not enough. With Boot 2.7 the code would compile, but Hibernate 5 looks for
`javax.persistence` and would not see the entities. The imports and Spring Boot must change together.

The profile is off by default and prints a warning when it runs. It stays as a reference, and for old code that is
merged later.

### What broke in the main code

- **Sleuth is gone.** Now `micrometer-tracing-bridge-brave` and `zipkin-reporter-brave`. A `WebClient` must come from
  the injected `WebClient.Builder`, otherwise the trace headers are not sent.
- **commons-lang 2 is gone.** Eventuate brought it, now it brings `commons-lang3`. Same classes, 55 imports.
- **Removed methods that were deprecated for years:** `Assert.notNull` without a message (Spring),
  `mappingException` (Jackson), `BodyInserters.fromObject` (WebFlux).
- **HTTP status is no longer an enum,** so `switch` does not work on `ClientResponse.statusCode()`.
- **Microservice canvas is removed until Boot 4.** Version 0.14 for Boot 3 has a branch on GitHub, but it was never
  published to Maven Central. Version 0.15 is for Boot 4. Lesson: source code on GitHub is not a release.
- **The old AWS SDK does not work with the new Jackson.** Version 1.11 uses a class that Jackson removed, so the
  DynamoDB client could not start. Only the integration tests found it. Upgraded to 1.12.797, the last 1.x version.
  Next: AWS SDK 2, because 1.x is no longer supported.

### What changed in the contract tests

- **Spring Cloud Contract 4 has no `messageFrom`.** A contract cannot say "when this command arrives" any more.
  The command is now in the `metadata` of the contract. The kitchen test sends it, the order test checks it.
- The contracts for the accounting and consumer services were changed in the same way. No test uses them, but the
  build still reads every contract to create the stubs.

### Result

| Check | Result |
|---|---|
| Unit, integration and contract tests | 65 of 65 |
| End-to-end tests | 3 of 3 |
| Component tests | 2 of 2, plus 2 Cucumber scenarios |
| Services that start and are healthy | 8 of 8 |

Same 72 tests as before: none missing, none new, none broken.

- **Going to 2.7 and Java 17 first paid off.** At 2.7 four services did not start. At 3.5 only one did not, because of
  the AWS SDK. JAXB, Springfox and Cucumber were already solved.
- **Hibernate 6 changed nothing for us.** All JPA tests passed without a change in the entities.
- **The Eventuate database scripts are the same** in both releases, so only the image versions changed.

## Step 5: Zipkin to OpenTelemetry and Jaeger

    services --OTLP/HTTP--> OpenTelemetry Collector --OTLP/gRPC--> Jaeger (http://localhost:16686)

| Before | After | Version from |
|---|---|---|
| `micrometer-tracing-bridge-brave` | `micrometer-tracing-bridge-otel` | Spring Boot BOM |
| `zipkin-reporter-brave` | `opentelemetry-exporter-otlp` | Spring Boot BOM |
| nothing | `eventuate-tram-spring-micrometer-tracing-starter` | Eventuate BOM |
| Zipkin 2.21 | Collector 0.167.0 and Jaeger 2.23.0 | `.env` |

Libraries follow the BOMs, because they share one classpath. The two servers can be newer, because the services
only talk OTLP to them.

The Eventuate module puts the trace context into the message headers. So one trace now follows a saga over Kafka:
revising an order shows 6 services in one trace.

Known limits:

- **Jaeger says "Incomplete" and shows the consumers next to the producers, not below them.** The trace id is
  right, the parent is missing. In the source I read, `ObservationHelper.startConsumerObservation` starts one
  extra span from the message headers and nobody ends it. A span that never ends is never exported, but the
  consumer span has it as parent.
- **The trace stops at `accounting-service`.** It is event sourced: the reply to the saga is first stored as an event
  and sent later by another handler. The module covers Tram messages, not these events.
- Jaeger 2.23 has no `/api/services` any more. Use `/api/v3/services`.
