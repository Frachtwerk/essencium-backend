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

package de.frachtwerk.essencium.backend.controller;

import de.frachtwerk.essencium.backend.configuration.properties.AppProperties;
import de.frachtwerk.essencium.backend.configuration.properties.OAuth2ClientRegistrationProperties;
import de.frachtwerk.essencium.backend.configuration.properties.auth.AppJwtProperties;
import de.frachtwerk.essencium.backend.configuration.properties.auth.AppOAuth2Properties;
import de.frachtwerk.essencium.backend.model.AbstractBaseUser;
import de.frachtwerk.essencium.backend.model.SessionTokenType;
import de.frachtwerk.essencium.backend.model.dto.LoginRequest;
import de.frachtwerk.essencium.backend.model.dto.TokenResponse;
import de.frachtwerk.essencium.backend.security.JwtTokenAuthenticationFilter;
import de.frachtwerk.essencium.backend.security.event.CustomAuthenticationSuccessEvent;
import de.frachtwerk.essencium.backend.service.JwtTokenService;
import io.jsonwebtoken.JwtException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/auth")
@ConditionalOnProperty(
    value = "essencium.overrides.auth-controller",
    havingValue = "false",
    matchIfMissing = true)
@Tag(name = "AuthenticationController", description = "Set of endpoints used for authentication")
@Slf4j
@RequiredArgsConstructor
public class AuthenticationController {
  private final AppProperties appProperties;
  private final AppJwtProperties appJwtProperties;
  private final JwtTokenService jwtTokenService;
  private final JwtTokenAuthenticationFilter jwtTokenAuthenticationFilter;
  private final AuthenticationManager authenticationManager;
  private final ApplicationEventPublisher applicationEventPublisher;
  private final OAuth2ClientRegistrationProperties oAuth2ClientRegistrationProperties;
  private final AppOAuth2Properties appOAuth2Properties;

  public static @Nullable String getBearerTokenHeader(HttpServletRequest request) {
    return request.getHeader(HttpHeaders.AUTHORIZATION);
  }

  @PostMapping("/token")
  @Operation(
      summary = "Login with username and password",
      description = "Log in to request a new JWT token using username and password")
  public TokenResponse postLogin(
      @RequestBody @Validated LoginRequest login,
      @RequestHeader(value = HttpHeaders.USER_AGENT, required = false)
          @Parameter(schema = @Schema(type = "string"))
          @Nullable String userAgent,
      HttpServletRequest request,
      HttpServletResponse response) {
    try {
      // Authenticate using username and password
      Authentication authentication =
          authenticationManager.authenticate(
              new UsernamePasswordAuthenticationToken(login.username(), login.password()));
      applicationEventPublisher.publishEvent(
          new CustomAuthenticationSuccessEvent(
              authentication,
              String.format("Login successful for user %s", authentication.getName())));

      // Get refresh token
      String refreshToken =
          jwtTokenService.login(
              ((AbstractBaseUser<? extends Serializable>)
                      Objects.requireNonNull(authentication.getPrincipal()))
                  .toEssenciumUserDetails(),
              userAgent);

      // Store refresh token as cookie limited to renew endpoint (including context and servlet
      // path)
      Cookie cookie = new Cookie("refreshToken", refreshToken);
      cookie.setHttpOnly(true);
      cookie.setPath(JwtTokenAuthenticationFilter.renewRequestUri(request));
      cookie.setMaxAge(appJwtProperties.getRefreshTokenExpiration());
      cookie.setDomain(appProperties.getDomain());
      cookie.setSecure(true);

      response.addCookie(cookie);

      // create first access token and return it.
      return new TokenResponse(jwtTokenService.renew(refreshToken, userAgent));

    } catch (InternalAuthenticationServiceException e) {
      // the authentication backend failed, which is not a rejected credential
      throw e;
    } catch (AuthenticationException | JwtException | IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage(), e);
    }
  }

  @PostMapping("/renew")
  @CrossOrigin(origins = "${app.url}", allowCredentials = "true")
  @Operation(
      summary = "Renew access token",
      description = "Request a new JWT access token, given a valid refresh token")
  public TokenResponse postRenew(
      @RequestHeader(value = HttpHeaders.USER_AGENT) String userAgent,
      @CookieValue(value = "refreshToken") String refreshToken,
      HttpServletRequest request) {
    try {
      // Check if refresh token is valid
      if (!jwtTokenAuthenticationFilter
          .getAuthentication(refreshToken, request)
          .isAuthenticated()) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid");
      }

      // Check if session token and access token belong together
      String bearerToken = getBearerTokenHeader(request);
      if (Objects.nonNull(bearerToken)) {
        String accessToken =
            JwtTokenAuthenticationFilter.extractBearerToken(
                bearerToken); // bearerToken.replace("Bearer ", "");

        String tokenType = jwtTokenService.verifyToken(accessToken).getHeader().getType();
        if (!SessionTokenType.ACCESS.name().equals(tokenType)) {
          throw new ResponseStatusException(
              HttpStatus.FORBIDDEN, "Only access tokens are allowed for this endpoint");
        }

        if (!jwtTokenService.isAccessTokenValid(refreshToken, accessToken)) {
          throw new ResponseStatusException(
              HttpStatus.UNAUTHORIZED, "Refresh token and access token do not belong together");
        }
      } else {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No access token provided");
      }
    } catch (InternalAuthenticationServiceException e) {
      // the authentication backend failed, which is not a rejected credential
      throw e;
    } catch (AuthenticationException | JwtException | IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage(), e);
    }

    // Renew token
    return new TokenResponse(jwtTokenService.renew(refreshToken, userAgent));
  }

  @GetMapping("/oauth-registrations")
  @Operation(
      summary = "Get OAuth2 client registrations",
      description =
          "Returns a map of OAuth2 client registrations with their names, URLs, and images")
  public Map<String, Map<String, Object>> getRegistrations() {
    if (!appOAuth2Properties.isEnabled()
        || Objects.isNull(oAuth2ClientRegistrationProperties.getRegistration())) {
      return Map.of();
    }
    Map<String, Map<String, Object>> map =
        oAuth2ClientRegistrationProperties.getRegistration().entrySet().stream()
            .collect(
                Collectors.toMap(
                    Map.Entry::getKey,
                    entry -> {
                      Map<String, Object> result = new HashMap<>();
                      result.put(
                          "name",
                          Objects.requireNonNullElse(
                              entry.getValue().getClientName(), entry.getKey()));
                      result.put("url", "/oauth2/authorization/" + entry.getKey());
                      result.put(
                          "imageUrl",
                          Objects.requireNonNullElse(entry.getValue().getImageUrl(), ""));
                      return result;
                    }));
    for (Map.Entry<String, Map<String, Object>> entry : map.entrySet()) {
      Optional<OAuth2ClientRegistrationProperties.ClientProvider> clientProvider =
          Optional.ofNullable(oAuth2ClientRegistrationProperties.getProvider().get(entry.getKey()));
      entry
          .getValue()
          .put(
              "allowSignup",
              clientProvider
                  .map(OAuth2ClientRegistrationProperties.ClientProvider::getAllowSignup)
                  .orElseGet(appOAuth2Properties::isAllowSignup));
      entry
          .getValue()
          .put(
              "updateRole",
              clientProvider
                  .map(OAuth2ClientRegistrationProperties.ClientProvider::getUpdateRole)
                  .orElseGet(appOAuth2Properties::isUpdateRole));
    }
    return map;
  }

  @PostMapping("/logout")
  @Parameter(
      in = ParameterIn.QUERY,
      name = "redirectUrl",
      description = "URL to redirect to after logout",
      schema = @Schema(type = "string", format = "uri", example = "https://example.com/logout"))
  @Operation(summary = "Logout the currently logged-in user")
  public void logout(
      @RequestHeader(value = HttpHeaders.AUTHORIZATION) @NotNull final String authorizationHeader,
      @RequestParam(value = "redirectUrl", required = false) @Nullable String redirectUrl,
      @NotNull HttpServletResponse response) {
    if (StringUtils.isBlank(redirectUrl)) {
      redirectUrl = appProperties.getDefaultLogoutRedirectUrl();
    }
    // Create URI from redirect URL to validate it as a valid URI
    URI redirectUri = null;
    try {
      redirectUri = new URI(redirectUrl);
    } catch (URISyntaxException e) {
      log.error("Invalid redirect URL: {}", redirectUrl, e);
      jwtTokenService.logout(
          authorizationHeader, null, oAuth2ClientRegistrationProperties, response);
      return;
    }

    if (!isRedirectUrlAllowed(redirectUri)) {
      log.error("Invalid redirect URL: {}", redirectUrl);
      jwtTokenService.logout(
          authorizationHeader, null, oAuth2ClientRegistrationProperties, response);
      return;
    }

    jwtTokenService.logout(
        authorizationHeader, redirectUri, oAuth2ClientRegistrationProperties, response);
  }

  @RequestMapping(value = "/**", method = RequestMethod.OPTIONS)
  @Operation(
      summary = "Collection options",
      description = "Returns the allowed HTTP methods for the authentication endpoints.")
  public ResponseEntity<?> collectionOptions() {
    return ResponseEntity.ok().allow(getAllowedMethods().toArray(new HttpMethod[0])).build();
  }

  protected Set<HttpMethod> getAllowedMethods() {
    return Set.of(HttpMethod.HEAD, HttpMethod.POST, HttpMethod.OPTIONS);
  }

  private boolean isRedirectUrlAllowed(URI redirectUrl) {
    return appProperties.getAllowedLogoutRedirectUrls().stream()
        .anyMatch(allowedUrl -> {
          String redirectUrlString = redirectUrl.toString();
          return allowedUrl.contains("*")
              ? redirectUrlString.matches(allowedUrl.replace("*", ".*"))
              : redirectUrlString.equals(allowedUrl);
        });
  }
}
