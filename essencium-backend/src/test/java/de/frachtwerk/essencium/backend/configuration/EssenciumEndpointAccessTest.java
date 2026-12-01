/*
 * Copyright (C) 2026 Frachtwerk GmbH, Leopoldstraße 7C, 76133 Karlsruhe.
 *
 * This file is part of essencium-backend.
 *
 * essencium-backend is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * essencium-backend is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with essencium-backend. If not, see <http://www.gnu.org/licenses/>.
 */

package de.frachtwerk.essencium.backend.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.frachtwerk.essencium.backend.configuration.EssenciumEndpointAccess.Access;
import de.frachtwerk.essencium.backend.configuration.EssenciumEndpointAccess.Rule;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.util.matcher.RequestMatcher;

class EssenciumEndpointAccessTest {

  private static final EssenciumEndpointAccess DEFAULTS = EssenciumEndpointAccess.defaults();

  @ParameterizedTest
  @CsvSource({
    "POST, /auth/token, PUBLIC",
    "GET, /auth/oauth-registrations, PUBLIC",
    "POST, /sentry/feedback, PUBLIC",
    "GET, /v3/api-docs, PUBLIC",
    "GET, /swagger-ui/index.html, PUBLIC",
    "HEAD, /v1/translations/de, PUBLIC",
    "GET, /v1/translations, PUBLIC",
    "GET, /v1/translations/{locale}, PUBLIC",
    "PUT, /v1/translations/{locale}, PROTECTED",
    "DELETE, /v1/translations/{locale}/{key}, PROTECTED",
    "POST, /v1/reset-credentials, PUBLIC",
    "POST, /v1/set-password, PUBLIC",
    "POST, /v1/contact, OPTIONAL",
    "GET, /v1, PROTECTED",
    "GET, /v1/users, PROTECTED",
    "GET, /v1/users/{id}, PROTECTED",
    "GET, /v1/translationsfoo, PROTECTED",
  })
  void defaultAccessMatchesRequestMatchers(String method, String path, Access expected) {
    assertAccess(DEFAULTS, method, path, expected);
  }

  @ParameterizedTest
  @CsvSource({"POST, /auth/renew", "POST, /auth/logout"})
  void controllerAuthEndpointsAreDocumentedAsProtected(String method, String path) {
    assertThat(DEFAULTS.of(HttpMethod.valueOf(method), path)).isEqualTo(Access.PROTECTED);

    // the filter chain lets them pass, the controller checks the bearer token itself
    assertThat(DEFAULTS.publicUrls().matches(new MockHttpServletRequest(method, path))).isTrue();
  }

  @Test
  void otherAuthEndpointsStayPublic() {
    assertThat(DEFAULTS.of(HttpMethod.GET, "/auth/renew")).isEqualTo(Access.PUBLIC);
    assertThat(DEFAULTS.of(HttpMethod.POST, "/auth/token")).isEqualTo(Access.PUBLIC);
  }

  @Test
  void additionalRulesExtendDefaults() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .withDefaults()
            .protect("/v2/**")
            .permit(HttpMethod.GET, "/v2/status")
            .optionalAuth("/v2/feedback/**")
            .build();

    assertAccess(access, "GET", "/v2/orders", Access.PROTECTED);
    assertAccess(access, "GET", "/v2/status", Access.PUBLIC);
    assertAccess(access, "POST", "/v2/status", Access.PROTECTED);
    assertAccess(access, "POST", "/v2/feedback", Access.OPTIONAL);
    assertAccess(access, "GET", "/v1/users", Access.PROTECTED);
    assertAccess(access, "POST", "/auth/token", Access.PUBLIC);
  }

  @Test
  void defaultRulesCanBeOverridden() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .withDefaults()
            .removePublic(Rule.of(HttpMethod.GET, "/v1/translations/**"))
            .removeOptionalAuth(Rule.of("/v1/contact/**"))
            .removeTokenCheckedByController(Rule.of(HttpMethod.POST, "/auth/logout"))
            .build();

    assertAccess(access, "GET", "/v1/translations", Access.PROTECTED);
    assertAccess(access, "POST", "/v1/contact", Access.PROTECTED);
    assertThat(access.of(HttpMethod.POST, "/auth/logout")).isEqualTo(Access.PUBLIC);
    assertThat(access.publicRules()).doesNotContain(Rule.of(HttpMethod.GET, "/v1/translations/**"));
  }

  @Test
  void removingAMissingRuleFails() {
    EssenciumEndpointAccess.Builder builder = EssenciumEndpointAccess.builder().withDefaults();

    // the default rule is restricted to GET, a rule for all methods does not exist
    Rule translationsForAllMethods = Rule.of("/v1/translations/**");
    Rule v2 = Rule.of("/v2/**");
    Rule contactPost = Rule.of(HttpMethod.POST, "/v1/contact/**");
    Rule renewForAllMethods = Rule.of("/auth/renew");

    assertThatThrownBy(() -> builder.removePublic(translationsForAllMethods))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("/v1/translations/**");
    assertThatThrownBy(() -> builder.removeProtected(v2))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> builder.removeOptionalAuth(contactPost))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> builder.removeTokenCheckedByController(renewForAllMethods))
        .isInstanceOf(IllegalArgumentException.class);

    // nothing was removed
    assertAccess(builder.build(), "GET", "/v1/translations/de", Access.PUBLIC);
  }

  @Test
  void builderRuleListsAreReadOnly() {
    EssenciumEndpointAccess.Builder builder = EssenciumEndpointAccess.builder().withDefaults();

    List<Rule> publicRules = builder.publicRules();
    List<Rule> tokenCheckedByControllerRules = builder.tokenCheckedByControllerRules();

    assertThat(publicRules).contains(Rule.of("/swagger-ui/**"));
    assertThatThrownBy(publicRules::clear).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(tokenCheckedByControllerRules::clear)
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void getRulesApplyToHead() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .protect(HttpMethod.GET, "/v2/reports/**")
            .protect("/v3/**")
            .permit(HttpMethod.GET, "/v3/health/**")
            .optionalAuth(HttpMethod.GET, "/v3/feed")
            .tokenCheckedByController(HttpMethod.GET, "/v4/session")
            .build();

    // Spring MVC handles HEAD with the GET handler, so HEAD must not bypass a GET rule
    assertAccess(access, "HEAD", "/v2/reports/42", Access.PROTECTED);
    assertAccess(access, "GET", "/v2/reports/42", Access.PROTECTED);
    assertAccess(access, "POST", "/v2/reports/42", Access.PUBLIC);
    assertAccess(access, "HEAD", "/v3/health", Access.PUBLIC);
    assertAccess(access, "HEAD", "/v3/health/liveness", Access.PUBLIC);
    assertAccess(access, "HEAD", "/v3/feed", Access.OPTIONAL);
    assertThat(access.of(HttpMethod.HEAD, "/v4/session")).isEqualTo(Access.PROTECTED);
    assertThat(access.of(HttpMethod.HEAD, "/v2/reports/{id}")).isEqualTo(Access.PROTECTED);
  }

  @Test
  void tokenCheckedByControllerWithoutMethodAppliesToAllMethods() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder().tokenCheckedByController("/v2/session/**").build();

    assertThat(access.of(HttpMethod.GET, "/v2/session")).isEqualTo(Access.PROTECTED);
    assertThat(access.of(HttpMethod.DELETE, "/v2/session/{id}")).isEqualTo(Access.PROTECTED);
    assertThat(access.publicUrls().matches(new MockHttpServletRequest("DELETE", "/v2/session/1")))
        .isTrue();
  }

  @Test
  void templatesWithConstrainedVariablesAreDocumentedAsProtected() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder().protect("/v2/orders/{id:[0-9]+}").build();

    assertThat(access.of(HttpMethod.GET, "/v2/orders/{id}")).isEqualTo(Access.PROTECTED);
    assertAccess(access, "GET", "/v2/orders/123", Access.PROTECTED);
    assertAccess(access, "GET", "/v2/orders/abc", Access.PUBLIC);
  }

  @Test
  void templatesPartlyCoveredByProtectedLiteralAreDocumentedAsProtected() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .protect("/v2/orders/export")
            .protect("/v2/order-*")
            .build();

    assertThat(access.of(HttpMethod.GET, "/v2/orders/{id}")).isEqualTo(Access.PROTECTED);
    assertThat(access.of(HttpMethod.GET, "/v2/order-{id}")).isEqualTo(Access.PROTECTED);
    assertThat(access.of(HttpMethod.GET, "/v2/orders/{id}/items")).isEqualTo(Access.PUBLIC);
  }

  @Test
  void templatesArePublicOrOptionalOnlyIfAllValuesAre() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .protect("/v2/**")
            .permit("/v2/orders/{id:[0-9]+}")
            .permit("/v2/status/{*rest}")
            .optionalAuth("/v2/feedback/*")
            .optionalAuth("/v2/comments/{id:[0-9]+}")
            .build();

    assertThat(access.of(HttpMethod.GET, "/v2/orders/{id}")).isEqualTo(Access.PROTECTED);
    assertAccess(access, "GET", "/v2/orders/123", Access.PUBLIC);
    assertThat(access.of(HttpMethod.GET, "/v2/status/{name}/{detail}")).isEqualTo(Access.PUBLIC);
    assertThat(access.of(HttpMethod.POST, "/v2/feedback/{id}")).isEqualTo(Access.OPTIONAL);
    assertThat(access.of(HttpMethod.POST, "/v2/comments/{id}")).isEqualTo(Access.PROTECTED);
    assertThat(access.of(HttpMethod.GET, "/v3/orders/{id}")).isEqualTo(Access.PUBLIC);
  }

  @Test
  void templateVariablesInRulesDoNotMatchEmptySegments() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .protect("/v2/**")
            .permit("/v2/{id}/{action}")
            .permit("/v2/files/*/*")
            .build();

    assertThat(access.of(HttpMethod.GET, "/v2/{id}/")).isEqualTo(Access.PROTECTED);
    assertAccess(access, "GET", "/v2/123/", Access.PROTECTED);
    assertThat(access.of(HttpMethod.GET, "/v2/{id}/details")).isEqualTo(Access.PUBLIC);
    assertAccess(access, "GET", "/v2/123/details", Access.PUBLIC);
    // in contrast to {name}, the wildcard * matches an empty last segment
    assertThat(access.of(HttpMethod.GET, "/v2/files/{id}/")).isEqualTo(Access.PUBLIC);
    assertAccess(access, "GET", "/v2/files/123/", Access.PUBLIC);
  }

  @Test
  void multiSegmentTemplatesArePublicOnlyIfAllExpansionsAre() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .protect("/v2/**")
            .permit("/v2/{id}")
            .permit("/v2/public/**")
            .optionalAuth("/v2/feedback/{*rest}")
            .build();

    // a single-segment rule does not cover all expansions of a catch-all
    assertThat(access.of(HttpMethod.GET, "/v2/{*rest}")).isEqualTo(Access.PROTECTED);
    assertThat(access.of(HttpMethod.GET, "/v2/{id}/**")).isEqualTo(Access.PROTECTED);
    assertThat(access.of(HttpMethod.GET, "/v2/**")).isEqualTo(Access.PROTECTED);
    assertAccess(access, "GET", "/v2/a/b", Access.PROTECTED);
    // multi-segment rules do
    assertThat(access.of(HttpMethod.GET, "/v2/public/{*rest}")).isEqualTo(Access.PUBLIC);
    assertThat(access.of(HttpMethod.GET, "/v2/public/**")).isEqualTo(Access.PUBLIC);
    assertThat(access.of(HttpMethod.POST, "/v2/feedback/**")).isEqualTo(Access.OPTIONAL);
    assertThat(access.of(HttpMethod.GET, "/v3/{*rest}")).isEqualTo(Access.PUBLIC);
  }

  @Test
  void catchAllTemplatesIncludeEmptySegments() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .protect("/v2/**")
            .permit("/v2")
            .permit("/v2/{id}/**")
            .permit("/v2/files/**")
            .build();

    // {id} matches neither /v2/ nor /v2//a, both of which /v2/{*rest} matches
    assertThat(access.of(HttpMethod.GET, "/v2/{*rest}")).isEqualTo(Access.PROTECTED);
    assertAccess(access, "GET", "/v2", Access.PUBLIC);
    assertAccess(access, "GET", "/v2/", Access.PROTECTED);
    assertAccess(access, "GET", "/v2//a", Access.PROTECTED);
    assertAccess(access, "GET", "/v2/a/", Access.PUBLIC);
    assertThat(access.of(HttpMethod.GET, "/v2/files/{*path}")).isEqualTo(Access.PUBLIC);
    assertAccess(access, "GET", "/v2/files/", Access.PUBLIC);
  }

  @Test
  void wildcardTemplatesMayBeEmpty() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .protect("/v2/**")
            .permit("/v2/{id}")
            .permit("/v2/files/*")
            .build();

    // {id} does not match an empty segment, but the mapping /v2/* matches /v2/
    assertThat(access.of(HttpMethod.GET, "/v2/*")).isEqualTo(Access.PROTECTED);
    assertAccess(access, "GET", "/v2/", Access.PROTECTED);
    assertThat(access.of(HttpMethod.GET, "/v2/files/*")).isEqualTo(Access.PUBLIC);
    assertAccess(access, "GET", "/v2/files/", Access.PUBLIC);
  }

  @Test
  void composedTemplateSegmentsAreCoveredByEquivalentRules() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder()
            .protect("/v2/**")
            .permit("/v2/files/{name}.json")
            .permit("/v2/ids/{id:[0-9]+}.json")
            .optionalAuth("/v2/images/{name}.png")
            .build();

    assertThat(access.of(HttpMethod.GET, "/v2/files/{file}.json")).isEqualTo(Access.PUBLIC);
    assertAccess(access, "GET", "/v2/files/report.json", Access.PUBLIC);
    assertThat(access.of(HttpMethod.GET, "/v2/images/{name}.png")).isEqualTo(Access.OPTIONAL);
    assertAccess(access, "GET", "/v2/images/logo.png", Access.OPTIONAL);
    assertThat(access.of(HttpMethod.GET, "/v2/files/{name}.xml")).isEqualTo(Access.PROTECTED);
    // the values of {id} are unknown, the regex may reject some of them
    assertThat(access.of(HttpMethod.GET, "/v2/ids/{id}.json")).isEqualTo(Access.PROTECTED);
  }

  @Test
  void rulesAreRelativeToTheServletPath() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder().withDefaults().servletPath("/api/").build();

    // the request matchers see the servlet path, the documented paths do not contain it
    assertThat(matches(access.protectedUrls(), "GET", "/api/v1/users")).isTrue();
    assertThat(matches(access.publicUrls(), "GET", "/api/v1/users")).isFalse();
    assertThat(matches(access.publicUrls(), "GET", "/api/v1/translations/de")).isTrue();
    assertThat(matches(access.publicUrls(), "HEAD", "/api/v1/translations/de")).isTrue();
    assertThat(matches(access.publicUrls(), "GET", "/api/v3/api-docs")).isTrue();
    assertThat(matches(access.requestMatcher("/v1/users/me"), "GET", "/api/v1/users/me")).isTrue();
    assertThat(matches(access.requestMatcher("/v1/users/me"), "GET", "/v1/users/me")).isFalse();
    assertThat(access.of(HttpMethod.GET, "/v1/users")).isEqualTo(Access.PROTECTED);
    assertThat(access.of(HttpMethod.GET, "/v1/translations/{locale}")).isEqualTo(Access.PUBLIC);
  }

  @Test
  void rootServletPathIsNoPrefix() {
    EssenciumEndpointAccess access =
        EssenciumEndpointAccess.builder().withDefaults().servletPath("/").build();

    assertAccess(access, "GET", "/v1/users", Access.PROTECTED);
    assertAccess(access, "GET", "/v1/translations/de", Access.PUBLIC);
  }

  @Test
  void invalidServletPathIsRejected() {
    EssenciumEndpointAccess.Builder builder = EssenciumEndpointAccess.builder();

    assertThatThrownBy(() -> builder.servletPath("api"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> builder.servletPath("/api/*"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static boolean matches(RequestMatcher matcher, String method, String uri) {
    return matcher.matches(new MockHttpServletRequest(method, uri));
  }

  @Test
  void emptyRulesMakeEverythingPublic() {
    EssenciumEndpointAccess access = EssenciumEndpointAccess.builder().build();

    assertAccess(access, "GET", "/v1/users", Access.PUBLIC);
  }

  @Test
  void builtRulesAreImmutable() {
    List<Rule> protectedRules = DEFAULTS.protectedRules();
    Rule rule = Rule.of("/v2/**");

    assertThatThrownBy(() -> protectedRules.add(rule))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  /** the request matchers used by WebSecurityConfig must agree with the documented access */
  private static void assertAccess(
      EssenciumEndpointAccess access, String method, String path, Access expected) {
    assertThat(access.of(HttpMethod.valueOf(method), path))
        .as("%s %s", method, path)
        .isEqualTo(expected);

    MockHttpServletRequest withoutAuth = new MockHttpServletRequest(method, path);
    MockHttpServletRequest withAuth = new MockHttpServletRequest(method, path);
    withAuth.addHeader(HttpHeaders.AUTHORIZATION, "Bearer token");
    boolean publicWithoutAuth = access.publicUrls().matches(withoutAuth);
    boolean publicWithAuth = access.publicUrls().matches(withAuth);
    switch (expected) {
      case PUBLIC -> assertThat(publicWithoutAuth).as("%s %s", method, path).isTrue();
      case OPTIONAL -> {
        assertThat(publicWithoutAuth).as("%s %s", method, path).isTrue();
        assertThat(publicWithAuth).as("%s %s", method, path).isFalse();
      }
      case PROTECTED -> {
        assertThat(publicWithoutAuth).as("%s %s", method, path).isFalse();
        assertThat(access.protectedUrls().matches(withoutAuth)).as("%s %s", method, path).isTrue();
      }
    }
  }
}
