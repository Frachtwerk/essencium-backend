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

import jakarta.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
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
   * A path pattern (Spring {@link PathPattern} syntax, relative to the servlet path), optionally
   * restricted to an HTTP method.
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
      return rule.method() == null || rule.method().equals(method);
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
      PathPattern pathPattern = PathPatternParser.defaultInstance.parse("/" + segment);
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
      return pathPattern.matches(PathContainer.parsePath("/" + templateSegment));
    }
  }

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
  private final List<Rule> controllerAuthRules;

  private final List<CompiledRule> compiledProtectedRules;
  private final List<CompiledRule> compiledPublicRules;
  private final List<CompiledRule> compiledOptionalAuthRules;
  private final List<CompiledRule> compiledControllerAuthRules;

  /** number of segments a multi-segment template part is expanded to at most */
  private final int maxExpansion;

  private final RequestMatcher protectedUrls;
  private final RequestMatcher publicUrls;

  private EssenciumEndpointAccess(Builder builder) {
    this.protectedRules = List.copyOf(builder.protectedRules);
    this.publicRules = List.copyOf(builder.publicRules);
    this.optionalAuthRules = List.copyOf(builder.optionalAuthRules);
    this.controllerAuthRules = List.copyOf(builder.controllerAuthRules);

    this.compiledProtectedRules = CompiledRule.compile(protectedRules);
    this.compiledPublicRules = CompiledRule.compile(publicRules);
    this.compiledOptionalAuthRules = CompiledRule.compile(optionalAuthRules);
    this.compiledControllerAuthRules = CompiledRule.compile(controllerAuthRules);

    // longer expansions are matched by the same rules as this one: rules without a multi-segment
    // wildcard are shorter, and rules with one absorb additional unknown segments
    this.maxExpansion =
        Stream.of(
                    compiledProtectedRules,
                    compiledPublicRules,
                    compiledOptionalAuthRules,
                    compiledControllerAuthRules)
                .flatMap(List::stream)
                .mapToInt(rule -> rule.segments().size())
                .max()
                .orElse(0)
            + 1;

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

  public List<Rule> protectedRules() {
    return protectedRules;
  }

  public List<Rule> publicRules() {
    return publicRules;
  }

  public List<Rule> optionalAuthRules() {
    return optionalAuthRules;
  }

  public List<Rule> controllerAuthRules() {
    return controllerAuthRules;
  }

  /**
   * Determines the documented access of a request: how the security configuration treats it, except
   * for {@link #controllerAuthRules()}, which are {@link Access#PROTECTED} although the filter
   * chain lets them pass.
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
      return ofTemplate(method, expand(segments));
    }
    PathContainer pathContainer = PathContainer.parsePath(path);
    if (matchesAny(compiledControllerAuthRules, method, pathContainer)) {
      return Access.PROTECTED;
    }
    if (!matchesAny(compiledProtectedRules, method, pathContainer)
        || matchesAny(compiledPublicRules, method, pathContainer)) {
      return Access.PUBLIC;
    }
    if (matchesAny(compiledOptionalAuthRules, method, pathContainer)) {
      return Access.OPTIONAL;
    }
    return Access.PROTECTED;
  }

  /**
   * @param templates the expansions of a URI template, see {@link #expand(List)}
   */
  private Access ofTemplate(@Nullable HttpMethod method, List<List<String>> templates) {
    if (matchesAny(compiledControllerAuthRules, method, templates, true)) {
      return Access.PROTECTED;
    }
    if (!matchesAny(compiledProtectedRules, method, templates, true)
        || matchesAny(compiledPublicRules, method, templates, false)) {
      return Access.PUBLIC;
    }
    if (matchesAny(compiledOptionalAuthRules, method, templates, false)) {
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
    return List.of((path.startsWith("/") ? path.substring(1) : path).split("/", -1));
  }

  /** whether the segment contains a template variable or a wildcard */
  private static boolean isTemplated(String segment) {
    return segment.contains("{") || segment.contains("*");
  }

  /** whether the segment matches any number of segments: {@code **} or {@code {*name}} */
  private static boolean isMulti(String segment) {
    return segment.equals("**") || segment.startsWith("{*");
  }

  /** removes the names of variables without regex, e.g. {@code {name}.json} to {@code {}.json} */
  private static String normalize(String segment) {
    return PLAIN_VARIABLE.matcher(segment).replaceAll("{}");
  }

  private static boolean matchesAny(
      List<CompiledRule> rules, @Nullable HttpMethod method, PathContainer path) {
    return rules.stream().anyMatch(rule -> rule.matches(method, path));
  }

  private static RequestMatcher anyOf(List<Rule> rules) {
    if (rules.isEmpty()) {
      return request -> false;
    }
    return new OrRequestMatcher(
        rules.stream()
            .map(rule ->
                PathPatternRequestMatcher.withDefaults().matcher(rule.method(), rule.pattern()))
            .map(RequestMatcher.class::cast)
            .toList());
  }

  /**
   * Collects the rules. The rule lists are mutable, so {@link EndpointAccessCustomizer}s can remove
   * or replace default rules in addition to the convenience methods.
   */
  public static final class Builder {

    private final List<Rule> protectedRules = new ArrayList<>();
    private final List<Rule> publicRules = new ArrayList<>();
    private final List<Rule> optionalAuthRules = new ArrayList<>();
    private final List<Rule> controllerAuthRules = new ArrayList<>();

    private Builder() {}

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
    public Builder tokenCheckedByController(@Nullable HttpMethod method, String pattern) {
      controllerAuthRules.add(new Rule(method, pattern));
      return this;
    }

    public List<Rule> protectedRules() {
      return protectedRules;
    }

    public List<Rule> publicRules() {
      return publicRules;
    }

    public List<Rule> optionalAuthRules() {
      return optionalAuthRules;
    }

    public List<Rule> controllerAuthRules() {
      return controllerAuthRules;
    }

    public EssenciumEndpointAccess build() {
      return new EssenciumEndpointAccess(this);
    }
  }
}
