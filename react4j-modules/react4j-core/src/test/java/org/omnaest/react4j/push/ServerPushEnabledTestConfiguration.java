package org.omnaest.react4j.push;

import org.omnaest.react4j.EnableReactUIServerPush;
import org.springframework.context.annotation.Configuration;

/**
 * Enables server push for exactly the test contexts that list this class (e.g. {@code @SpringBootTest(classes = {..., this})}).
 * <p>
 * Deliberately OUTSIDE {@code org.omnaest.react4j.service} and {@code org.omnaest.react4j.component}: {@code @EnableReactUI} component-scans
 * those two packages, and on this module's test classpath that scan also registers every {@code @Configuration} test class beneath them (a
 * nested {@code @SpringBootApplication} included). A push-enabling configuration there would enable push in EVERY test context of the module, and
 * no test could observe an application without it (plan-363 S1, AE0).
 */
@Configuration
@EnableReactUIServerPush
public class ServerPushEnabledTestConfiguration
{
}
