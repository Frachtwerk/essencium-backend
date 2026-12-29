# Model

## AbstractBaseModel

`AbstractBaseModel<ID extends Serializable>` is the `@MappedSuperclass` for entities managed by `AbstractEntityService` (users, API tokens, application entities). `Role`, `Right`, `Translation` and `SessionToken` do not extend it. It implements `Identifiable<ID>` (`getId()`, `setId()`), `TitleConvention<ID>` (`getTitle()`, used for `BasicRepresentation`) and `Cloneable` (shallow `clone()`, used by `patch`).

Entities either extend one of the ID base classes `UUIDModel`, `SequenceIdModel` or `IdentityIdModel` (see [ID models](../index.md#id-models)), or declare the ID themselves. Subclasses have to implement `getTitle()`.

| Field       | Type            | Set by                                       |
| ----------- | --------------- | -------------------------------------------- |
| `createdBy` | `String`        | `@CreatedBy`, username (email) of the caller |
| `updatedBy` | `String`        | `@LastModifiedBy`, username of the caller    |
| `createdAt` | `LocalDateTime` | `@CreatedDate`                               |
| `updatedAt` | `LocalDateTime` | `@LastModifiedDate`                          |

The fields are filled by Spring Data JPA auditing (`AuditingEntityListener`). `AuditingConfig` enables auditing and provides the username of the authenticated user from the security context as auditor; without an authenticated user (e.g. during data initialization) `createdBy`/`updatedBy` stay `null`.

## AbstractBaseUser

`AbstractBaseUser<ID>` extends `AbstractBaseModel<ID>` and implements `BaseEssenciumUserDetails<ID>` (a Spring Security `UserDetails`). The application's user entity extends it and declares the ID field and `getTitle()`, see `User` in the development applications.

| Field                 | Type        | Notes                                                                                                                   |
| --------------------- | ----------- | ----------------------------------------------------------------------------------------------------------------------- |
| `email`               | `String`    | `@NotEmpty`, `@Email`, unique, max. 150 characters; trimmed and lower-cased before insert and update; also the username |
| `firstName`           | `String`    | `@NotEmpty`                                                                                                             |
| `lastName`            | `String`    | `@NotEmpty`                                                                                                             |
| `password`            | `String`    | hash from the `DelegatingPasswordEncoder` (BCrypt), write-only in JSON                                                  |
| `passwordResetToken`  | `String`    | not serialized                                                                                                          |
| `locale`              | `Locale`    | default `Locale.GERMAN`                                                                                                 |
| `roles`               | `Set<Role>` | many-to-many, fetched eagerly                                                                                           |
| `enabled`             | `boolean`   | default `true`; `false` makes the account expired, disabled and its credentials expired                                 |
| `loginDisabled`       | `boolean`   | default `false`; `true` locks the account, set by the brute force protection                                            |
| `failedLoginAttempts` | `int`       | not serialized, counted by `BruteForceProtectionService`                                                                |
| `source`              | `String`    | authentication source: `local` (default if `null`), `ldap` or the OAuth2 provider name                                  |

Application-specific fields (e.g. `phone` and `mobile` in the development applications) belong to the application's user entity.

`getAuthorities()` returns the rights of all roles plus one authority per role name. `toEssenciumUserDetails()` creates the `EssenciumUserDetails` that are written into the JWT. Override `getAdditionalClaims()` to add claims to the access token.

!!! note

    After login, the principal of a request is an `EssenciumUserDetails` built
    from the JWT claims (ID, username, names, locale, roles, rights, additional
    claims), not the user entity. Load the entity with
    `AbstractUserService#getCompleteUserFromAUTHUSERDetails` if you need more.
