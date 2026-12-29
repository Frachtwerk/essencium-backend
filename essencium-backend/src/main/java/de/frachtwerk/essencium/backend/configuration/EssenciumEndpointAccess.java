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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AndRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestHeaderRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * Access rules of the endpoints, shared by {@link WebSecurityConfig} (request matchers) and {@link
 * PublicEndpointsOpenApiCustomizer} (documented security requirements).
 *
 * <p>The rules start with the Essencium defaults (see {@link Builder#withDefaults()}) and can be
 * extended or overridden by registering {@link EndpointAccessCustomizer} beans.
 */
public final class EssenciumEndpointAccess {

  public enum Access {
    /** no authentication required */
    PUBLIC,
    /** authentication is evaluated if an {@code Authorization} header is present */
    OPTIONAL,
    /** authentication required */
    PROTECTED
  }

  /**
   * A path pattern (Spring {@link PathPattern} syntax), optionally restricted to an HTTP method.
   *
   * <p>The pattern is relative to the servlet path ({@code spring.mvc.servlet.path}), like the
   * paths of the controller mappings and of the OpenAPI document: with the servlet path {@code
   * /api}, {@code /v1/**} matches requests to {@code /api/v1/**}. A rule for {@code GET} also
   * applies to {@code HEAD}, because Spring MVC handles {@code HEAD} requests with the {@code GET}
   * handler.
   *
   * @param method HTTP method, {@code null} for all methods
   * @param pattern path pattern, e.g. {@code /v1/translations/**}
   */
  public record Rule(@Nullable HttpMethod method, String pattern) {

    public static Rule of(String pattern) {
      return new Rule(null, pattern);
    }

    public static Rule of(HttpMethod method, String pattern) {
      return new Rule(method, pattern);
    }
  }

  /** a rule with its pattern parsed once, as a whole and per segment */
  private record CompiledRule(Rule rule, PathPattern pathPattern, List<Segment> segments) {

    static List<CompiledRule> compile(List<Rule> rules) {
      return rules.stream()
          .map(rule ->
              new CompiledRule(
                  rule,
                  PathPatternParser.defaultInstance.parse(rule.pattern()),
                  Segment.split(rule.pattern())))
          .toList();
    }

    boolean matches(@Nullable HttpMethod method, PathContainer path) {
      return methodMatches(method) && pathPattern.matches(path);
    }

    /**
     * Matches a URI template like {@code /v2/orders/{id}} segment by segment.
     *
     * @param possibly {@code true}: the rule matches at least one value of the template variables;
     *     {@code false}: the rule matches all values
     */
    boolean matchesTemplate(@Nullable HttpMethod method, List<String> template, boolean possibly) {
      return methodMatches(method) && matchesTemplate(0, template, 0, possibly);
    }

    private boolean matchesTemplate(
        int segmentIndex, List<String> template, int templateIndex, boolean possibly) {
      if (segmentIndex == segments.size()) {
        return templateIndex == template.size();
      }
      Segment segment = segments.get(segmentIndex);
      if (segment.kind() == SegmentKind.MULTI) {
        for (int i = templateIndex; i <= template.size(); i++) {
          if (matchesTemplate(segmentIndex + 1, template, i, possibly)) {
            return true;
          }
        }
        return false;
      }
      return templateIndex < template.size()
          && segment.matches(template.get(templateIndex), possibly)
          && matchesTemplate(segmentIndex + 1, template, templateIndex + 1, possibly);
    }

    private boolean methodMatches(@Nullable HttpMethod method) {
      return rule.method() == null
          || rule.method().equals(method)
          || (HttpMethod.GET.equals(rule.method()) && HttpMethod.HEAD.equals(method));
    }
  }

  private enum SegmentKind {
    /** {@code **} or {@code {*name}}: any number of segments */
    MULTI,
    /** {@code *} or {@code {name}}: any single segment */
    ANY,
    /** literal, partial wildcard or variable with regex */
    OTHER
  }

  /**
   * A segment of a rule pattern.
   *
   * @param pathPattern the parsed segment, {@code null} for {@link SegmentKind#MULTI}
   * @param normalized for literals combined with variables without regex (e.g. {@code
   *     {name}.json}): the segment with all variable names removed (e.g. {@code {}.json}),
   *     otherwise {@code null}
   * @param matchesEmpty whether the segment matches an empty segment ({@code *} does, {@code
   *     {name}} does not)
   */
  private record Segment(
      SegmentKind kind,
      @Nullable PathPattern pathPattern,
      @Nullable String normalized,
      boolean matchesEmpty) {

    static List<Segment> split(String pattern) {
      return segmentsOf(pattern).stream().map(Segment::of).toList();
    }

    private static Segment of(String segment) {
      if (isMulti(segment)) {
        return new Segment(SegmentKind.MULTI, null, null, true);
      }
      PathPattern pathPattern = PathPatternParser.defaultInstance.parse(SEPARATOR + segment);
      if (segment.equals("*")) {
        return new Segment(SegmentKind.ANY, pathPattern, null, true);
      }
      if (PLAIN_VARIABLE.matcher(segment).matches()) {
        return new Segment(SegmentKind.ANY, pathPattern, null, false);
      }
      boolean regexOrWildcard = segment.contains("*") || REGEX_VARIABLE.matcher(segment).find();
      return new Segment(
          SegmentKind.OTHER, pathPattern, regexOrWildcard ? null : normalize(segment), false);
    }

    boolean matches(String templateSegment, boolean possibly) {
      if (templateSegment.equals("*")) {
        // unknown value, possibly empty
        return kind == SegmentKind.ANY ? matchesEmpty || possibly : possibly;
      }
      if (isTemplated(templateSegment)) {
        // the values of a template variable are unknown, but never empty
        return kind == SegmentKind.ANY
            || (normalized != null && normalized.equals(normalize(templateSegment)))
            || possibly;
      }
      return Objects.requireNonNull(pathPattern)
          .matches(PathContainer.parsePath(SEPARATOR + templateSegment));
    }

    /** removes the names of variables without regex, e.g. {@code {name}.json} to {@code {}.json} */
    private static String normalize(String segment) {
      return PLAIN_VARIABLE.matcher(segment).replaceAll("{}");
    }
  }

  /** separator of path segments */
  private static final String SEPARATOR = "/";

  /** a variable without regex, e.g. {@code {name}} */
  private static final Pattern PLAIN_VARIABLE = Pattern.compile("\\{[^:*}]+}");

  /** a variable with regex, e.g. {@code {id:[0-9]+}} */
  private static final Pattern REGEX_VARIABLE = Pattern.compile("\\{[^}]*:");

  /**
   * placeholder for an unknown, possibly empty segment when expanding multi-segment templates: a
   * catch-all also matches empty segments, e.g. {@code /v2/{*rest}} matches {@code /v2/}, {@code
   * /v2/a/} and {@code /v2//a}
   */
  private static final String UNKNOWN_SEGMENT = "*";

  private final List<Rule> protectedRules;
  private final List<Rule> publicRules;
  private final List<Rule> optionalAuthRules;
  private final List<Rule> tokenCheckedByControllerRules;

  private final List<CompiledRule> compiledProtectedRules;
  private final List<CompiledRule> compiledPublicRules;
  private final List<CompiledRule> compiledOptionalAuthRules;
  private final List<CompiledRule> compiledTokenCheckedByControllerRules;

  /** number of segments a multi-segment template part is expanded to at most */
  private final int maxExpansion;

  /** the servlet path without trailing slash, e.g. {@code /api}, or an empty string */
  private final String servletPath;

  private final RequestMatcher protectedUrls;
  private final RequestMatcher publicUrls;

  private EssenciumEndpointAccess(Builder builder) {
    this.protectedRules = List.copyOf(builder.protectedRules);
    this.publicRules = List.copyOf(builder.publicRules);
    this.optionalAuthRules = List.copyOf(builder.optionalAuthRules);
    this.tokenCheckedByControllerRules = List.copyOf(builder.tokenCheckedByControllerRules);

    this.compiledProtectedRules = CompiledRule.compile(protectedRules);
    this.compiledPublicRules = CompiledRule.compile(publicRules);
    this.compiledOptionalAuthRules = CompiledRule.compile(optionalAuthRules);
    this.compiledTokenCheckedByControllerRules =
        CompiledRule.compile(tokenCheckedByControllerRules);

    // longer expansions are matched by the same rules as this one: rules without a multi-segment
    // wildcard are shorter, and rules with one absorb additional unknown segments
    this.maxExpansion =
        Stream.of(
                    compiledProtectedRules,
                    compiledPublicRules,
                    compiledOptionalAuthRules,
                    compiledTokenCheckedByControllerRules)
                .flatMap(List::stream)
                .mapToInt(rule -> rule.segments().size())
                .max()
                .orElse(0)
            + 1;

    this.servletPath = builder.servletPath;
    this.protectedUrls = anyOf(protectedRules);
    this.publicUrls =
        new OrRequestMatcher(
            new NegatedRequestMatcher(protectedUrls),
            anyOf(publicRules),
            // run the full filter chain to provide the user object if an auth header is present,
            // but otherwise let the request pass anyway
            new AndRequestMatcher(
                anyOf(optionalAuthRules),
                new NegatedRequestMatcher(
                    new RequestHeaderRequestMatcher(HttpHeaders.AUTHORIZATION))));
  }

  public static Builder builder() {
    return new Builder();
  }

  /**
   * @return the Essencium default rules without any customization
   */
  public static EssenciumEndpointAccess defaults() {
    return builder().withDefaults().build();
  }

  /** requests requiring authentication, unless matched by {@link #publicUrls()} */
  public RequestMatcher protectedUrls() {
    return protectedUrls;
  }

  /** requests excluded from Spring Security */
  public RequestMatcher publicUrls() {
    return publicUrls;
  }

  List<Rule> protectedRules() {
    return protectedRules;
  }

  List<Rule> publicRules() {
    return publicRules;
  }

  List<Rule> optionalAuthRules() {
    return optionalAuthRules;
  }

  List<Rule> tokenCheckedByControllerRules() {
    return tokenCheckedByControllerRules;
  }

  /**
   * Determines the documented access of a request: how the security configuration treats it, except
   * for the rules of {@link Builder#tokenCheckedByController(HttpMethod, String)}, which are {@link
   * Access#PROTECTED} although the filter chain lets them pass.
   *
   * <p>For a URI template like {@code /v2/orders/{id}} the access is determined conservatively: it
   * is only {@link Access#PUBLIC} or {@link Access#OPTIONAL} if this applies to all values of the
   * template variables. Wildcards in a template ({@code *}, {@code **}, {@code {*name}}), as
   * springdoc documents them for such mappings, are treated as unknown values as well.
   *
   * @param method HTTP method of the request, {@code null} matches only method independent rules
   * @param path request path or URI template relative to the servlet path, e.g. {@code
   *     /v1/users/{id}}
   */
  public Access of(@Nullable HttpMethod method, String path) {
    List<String> segments = segmentsOf(path);
    if (segments.stream().anyMatch(EssenciumEndpointAccess::isTemplated)) {
      List<List<String>> templates = expand(segments);
      return classify((rules, possibly) -> matchesAny(rules, method, templates, possibly));
    }
    PathContainer pathContainer = PathContainer.parsePath(path);
    return classify((rules, possibly) -> matchesAny(rules, method, pathContainer));
  }

  /** whether one of the rules matches a request path or URI template */
  @FunctionalInterface
  private interface RulesMatcher {
    /**
     * @param possibly for URI templates: {@code true} if a rule has to match at least one value of
     *     the template variables, {@code false} if the rules have to match all values; ignored for
     *     concrete paths
     */
    boolean matches(List<CompiledRule> rules, boolean possibly);
  }

  /**
   * The order of the checks: a token checked by the controller, then public, then optional
   * authentication, then protected. For URI templates, every check that leads to less
   * authentication has to apply to all values of the template variables.
   */
  private Access classify(RulesMatcher matcher) {
    if (matcher.matches(compiledTokenCheckedByControllerRules, true)) {
      return Access.PROTECTED;
    }
    if (!matcher.matches(compiledProtectedRules, true)
        || matcher.matches(compiledPublicRules, false)) {
      return Access.PUBLIC;
    }
    if (matcher.matches(compiledOptionalAuthRules, false)) {
      return Access.OPTIONAL;
    }
    return Access.PROTECTED;
  }

  /**
   * @param possibly {@code true}: a rule matches at least one value of at least one expansion;
   *     {@code false}: each expansion is matched for all values by a rule
   */
  private static boolean matchesAny(
      List<CompiledRule> rules,
      @Nullable HttpMethod method,
      List<List<String>> templates,
      boolean possibly) {
    if (possibly) {
      return templates.stream()
          .anyMatch(template ->
              rules.stream().anyMatch(rule -> rule.matchesTemplate(method, template, true)));
    }
    return templates.stream()
        .allMatch(template ->
            rules.stream().anyMatch(rule -> rule.matchesTemplate(method, template, false)));
  }

  /**
   * Expands each multi-segment part of a template ({@code **} or {@code {*name}}) to 0 up to {@link
   * #maxExpansion} unknown, possibly empty segments ({@link #UNKNOWN_SEGMENT}), e.g. {@code
   * /v2/{*rest}} to {@code /v2} followed by 0 up to {@link #maxExpansion} such segments
   */
  private List<List<String>> expand(List<String> template) {
    List<List<String>> expansions = List.of(List.of());
    for (String segment : template) {
      List<List<String>> next = new ArrayList<>();
      for (List<String> prefix : expansions) {
        if (isMulti(segment)) {
          for (int count = 0; count <= maxExpansion; count++) {
            List<String> expansion = new ArrayList<>(prefix);
            expansion.addAll(Collections.nCopies(count, UNKNOWN_SEGMENT));
            next.add(expansion);
          }
        } else {
          List<String> expansion = new ArrayList<>(prefix);
          expansion.add(segment);
          next.add(expansion);
        }
      }
      expansions = next;
    }
    return expansions;
  }

  private static List<String> segmentsOf(String path) {
    return List.of((path.startsWith(SEPARATOR) ? path.substring(1) : path).split(SEPARATOR, -1));
  }

  /** whether the segment contains a template variable or a wildcard */
  private static boolean isTemplated(String segment) {
    return segment.contains("{") || segment.contains("*");
  }

  /** whether the segment matches any number of segments: {@code **} or {@code {*name}} */
  private static boolean isMulti(String segment) {
    return segment.equals("**") || segment.startsWith("{*");
  }

  private static boolean matchesAny(
      List<CompiledRule> rules, @Nullable HttpMethod method, PathContainer path) {
    return rules.stream().anyMatch(rule -> rule.matches(method, path));
  }

  private RequestMatcher anyOf(List<Rule> rules) {
    if (rules.isEmpty()) {
      return request -> false;
    }
    return new OrRequestMatcher(rules.stream().flatMap(this::requestMatchers).toList());
  }

  /** a request matcher for a pattern relative to the servlet path */
  RequestMatcher requestMatcher(String pattern) {
    return matcherBuilder().matcher(pattern);
  }

  private PathPatternRequestMatcher.Builder matcherBuilder() {
    PathPatternRequestMatcher.Builder builder = PathPatternRequestMatcher.withDefaults();
    return servletPath.isEmpty() ? builder : builder.basePath(servletPath);
  }

  /** a rule for GET applies to HEAD as well, Spring MVC handles HEAD with the GET handler */
  private Stream<RequestMatcher> requestMatchers(Rule rule) {
    PathPatternRequestMatcher.Builder builder = matcherBuilder();
    if (HttpMethod.GET.equals(rule.method())) {
      return Stream.of(
          builder.matcher(HttpMethod.GET, rule.pattern()),
          builder.matcher(HttpMethod.HEAD, rule.pattern()));
    }
    return Stream.of(builder.matcher(rule.method(), rule.pattern()));
  }

  /**
   * Collects the rules. {@link EndpointAccessCustomizer}s add rules and remove default rules with
   * the {@code remove…} methods, which fail if the rule does not exist, so a changed default cannot
   * be kept unnoticed.
   */
  public static final class Builder {

    private final List<Rule> protectedRules = new ArrayList<>();
    private final List<Rule> publicRules = new ArrayList<>();
    private final List<Rule> optionalAuthRules = new ArrayList<>();
    private final List<Rule> tokenCheckedByControllerRules = new ArrayList<>();
    private String servletPath = "";

    private Builder() {}

    /**
     * Sets the servlet path ({@code spring.mvc.servlet.path}) the rules are relative to; done by
     * {@link EssenciumEndpointAccessConfig}.
     *
     * @param servletPath e.g. {@code /api} or {@code /api/}; {@code /} or an empty string for none
     */
    Builder servletPath(String servletPath) {
      String path =
          servletPath.endsWith("/")
              ? servletPath.substring(0, servletPath.length() - 1)
              : servletPath;
      if (!path.isEmpty() && (!path.startsWith("/") || path.contains("*"))) {
        throw new IllegalArgumentException("Invalid servlet path: " + servletPath);
      }
      this.servletPath = path;
      return this;
    }

    /**
     * Adds the Essencium defaults:
     *
     * <ul>
     *   <li>protected: {@code /v1/**}
     *   <li>public: {@code GET /v1/translations/**}, {@code /v1/reset-credentials/**}, {@code
     *       /v1/set-password/**}, {@code /v3/api-docs/**}, {@code /swagger-ui/**}
     *   <li>optional authentication: {@code /v1/contact/**}
     *   <li>token checked by the controller: {@code POST /auth/renew}, {@code POST /auth/logout}
     * </ul>
     */
    public Builder withDefaults() {
      protect("/v1/**");
      permit(HttpMethod.GET, "/v1/translations/**");
      permit("/v1/reset-credentials/**");
      permit("/v1/set-password/**");
      permit("/v3/api-docs/**");
      permit("/swagger-ui/**");
      optionalAuth("/v1/contact/**");
      tokenCheckedByController(HttpMethod.POST, "/auth/renew");
      tokenCheckedByController(HttpMethod.POST, "/auth/logout");
      return this;
    }

    /** requires authentication for matching requests, unless a public rule matches as well */
    public Builder protect(String pattern) {
      return protect(null, pattern);
    }

    public Builder protect(@Nullable HttpMethod method, String pattern) {
      protectedRules.add(new Rule(method, pattern));
      return this;
    }

    /**
     * excludes matching requests from Spring Security; requests outside all protected rules are
     * public anyway
     */
    public Builder permit(String pattern) {
      return permit(null, pattern);
    }

    public Builder permit(@Nullable HttpMethod method, String pattern) {
      publicRules.add(new Rule(method, pattern));
      return this;
    }

    /**
     * evaluates the authentication of matching protected requests only if an {@code Authorization}
     * header is present, otherwise lets them pass anonymously
     */
    public Builder optionalAuth(String pattern) {
      return optionalAuth(null, pattern);
    }

    public Builder optionalAuth(@Nullable HttpMethod method, String pattern) {
      optionalAuthRules.add(new Rule(method, pattern));
      return this;
    }

    /**
     * documents matching public requests as protected because the controller checks the bearer
     * token itself; does not change the request matchers
     */
    public Builder tokenCheckedByController(String pattern) {
      return tokenCheckedByController(null, pattern);
    }

    public Builder tokenCheckedByController(@Nullable HttpMethod method, String pattern) {
      tokenCheckedByControllerRules.add(new Rule(method, pattern));
      return this;
    }

    /**
     * removes a protected rule
     *
     * @throws IllegalArgumentException if there is no such rule (method and pattern must be equal)
     */
    public Builder removeProtected(Rule rule) {
      return remove(protectedRules, rule, "protected");
    }

    /**
     * removes a public rule
     *
     * @throws IllegalArgumentException if there is no such rule (method and pattern must be equal)
     */
    public Builder removePublic(Rule rule) {
      return remove(publicRules, rule, "public");
    }

    /**
     * removes an optional authentication rule
     *
     * @throws IllegalArgumentException if there is no such rule (method and pattern must be equal)
     */
    public Builder removeOptionalAuth(Rule rule) {
      return remove(optionalAuthRules, rule, "optional authentication");
    }

    /**
     * removes a rule for a token checked by the controller
     *
     * @throws IllegalArgumentException if there is no such rule (method and pattern must be equal)
     */
    public Builder removeTokenCheckedByController(Rule rule) {
      return remove(tokenCheckedByControllerRules, rule, "token checked by controller");
    }

    private Builder remove(List<Rule> rules, Rule rule, String kind) {
      if (!rules.remove(rule)) {
        throw new IllegalArgumentException(
            "No %s rule %s to remove, existing %s rules: %s".formatted(kind, rule, kind, rules));
      }
      return this;
    }

    /** the protected rules collected so far (read-only) */
    public List<Rule> protectedRules() {
      return Collections.unmodifiableList(protectedRules);
    }

    /** the public rules collected so far (read-only) */
    public List<Rule> publicRules() {
      return Collections.unmodifiableList(publicRules);
    }

    /** the optional authentication rules collected so far (read-only) */
    public List<Rule> optionalAuthRules() {
      return Collections.unmodifiableList(optionalAuthRules);
    }

    /** the rules for tokens checked by the controller collected so far (read-only) */
    public List<Rule> tokenCheckedByControllerRules() {
      return Collections.unmodifiableList(tokenCheckedByControllerRules);
    }

    public EssenciumEndpointAccess build() {
      return new EssenciumEndpointAccess(this);
    }
  }
}
