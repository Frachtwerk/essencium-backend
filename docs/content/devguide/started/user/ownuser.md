# Own User Entity

The examples are taken from `essencium-backend-development` (`Long` IDs from a sequence). For `UUID` IDs see `essencium-backend-development-uuid`. All classes live in sub-packages of `de.frachtwerk.essencium.backend` there; any package works as long as it is scanned, see [Environment](../configuration/environment.md).

## User

`AbstractBaseUser<ID>` contains the common fields (`email`, `firstName`, `lastName`, `password`, `locale`, `roles`, `enabled`, `loginDisabled`, `source`, ...). The entity adds the ID field and any additional fields, and implements `getTitle()`.

```java
@Data
@Entity
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@SuperBuilder(toBuilder = true)
public class User extends AbstractBaseUser<Long> {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "hibernate_sequence")
  @SequenceGenerator(
      name = "hibernate_sequence",
      sequenceName = "hibernate_sequence",
      allocationSize = 1)
  private Long id;

  private String phone;

  private String mobile;

  @Override
  public String getTitle() {
    return getFirstName() + " " + getLastName();
  }
}
```

Override `getAdditionalClaims()` to add claims to the access token (see the UUID application).

## UserDto

```java
@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
@NoArgsConstructor
public class UserDto extends BaseUserDto<Long> {
  private String phone;
  private String mobile;
}
```

## UserRepository

```java
@Repository
public interface UserRepository extends BaseUserRepository<User, Long> {}
```

## UserService

`convertDtoToEntity` and `getNewUser` are abstract. The other overrides are optional: `selfUpdate` (used by `PUT /v1/users/me`) and `selfUpdatePermittedFields` (used by `PATCH /v1/users/me`) allow users to change the additional fields themselves. By default they cover `firstName`, `lastName` and `locale`. The development application also overrides `getAllPreProcessing` to sort by `firstName` and `lastName` when `name` is requested; it is left out here.

```java
@Service
public class UserService
    extends AbstractUserService<User, EssenciumUserDetails<Long>, Long, UserDto> {

  @Autowired
  protected UserService(
      @NotNull UserRepository userRepository,
      @NotNull PasswordEncoder passwordEncoder,
      @NotNull UserMailService userMailService,
      @NotNull RoleService roleService,
      @NotNull AdminRightRoleCache adminRightRoleCache,
      @NotNull JwtTokenService jwtTokenService) {
    super(
        userRepository,
        passwordEncoder,
        userMailService,
        roleService,
        adminRightRoleCache,
        jwtTokenService);
  }

  @Override
  protected @NotNull <E extends UserDto> User convertDtoToEntity(
      @NotNull E entity, Optional<User> currentEntityOpt) {
    Set<Role> roles =
        entity.getRoles().stream().map(roleService::getByName).collect(Collectors.toSet());

    return User.builder()
        .email(entity.getEmail())
        .enabled(entity.isEnabled())
        .roles(roles)
        .firstName(entity.getFirstName())
        .lastName(entity.getLastName())
        .locale(entity.getLocale())
        .mobile(entity.getMobile())
        .phone(entity.getPhone())
        .source(entity.getSource())
        .id(entity.getId())
        .loginDisabled(entity.isLoginDisabled())
        .build();
  }

  @Override
  public User selfUpdate(User user, UserDto updateInformation) {
    user.setPhone(updateInformation.getPhone());
    user.setMobile(updateInformation.getMobile());
    return super.selfUpdate(user, updateInformation);
  }

  @Override
  protected Set<String> selfUpdatePermittedFields() {
    HashSet<String> fields = new HashSet<>(super.selfUpdatePermittedFields());
    fields.add("phone");
    fields.add("mobile");
    return fields;
  }

  @Override
  public UserDto getNewUser() {
    return new UserDto();
  }
}
```

## UserController

The type parameters are the entity, the user details type, the representation, the DTO, the specification and the ID type.

```java
@RestController
@RequestMapping("/v1/users")
public class UserController
    extends AbstractUserController<
        User,
        EssenciumUserDetails<Long>,
        UserRepresentation,
        UserDto,
        BaseUserSpec<User, Long>,
        Long> {

  protected UserController(UserService userService, UserAssembler assembler) {
    super(userService, assembler);
  }
}
```

To support additional filter parameters, replace `BaseUserSpec<User, Long>` with an interface extending it, as `UserSpec` in the UUID application does.

## UserRepresentation

Defines the JSON returned to clients. `ModelRepresentation` is a class of the development application that only contains `id`.

```java
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@SuperBuilder
public class UserRepresentation extends ModelRepresentation {
  private String firstName;
  private String lastName;
  private String phone;
  private String mobile;
  private String email;
  private Locale locale;
  private Set<Role> roles;
  private boolean enabled;
  private boolean loginDisabled;
  private String source;
}
```

## UserAssembler

```java
@Primary
@Component
public class UserAssembler extends AbstractRepresentationAssembler<User, UserRepresentation> {
  @Override
  public @NonNull UserRepresentation toModel(@NonNull User entity) {
    return UserRepresentation.builder()
        .id(entity.getId())
        .firstName(entity.getFirstName())
        .lastName(entity.getLastName())
        .phone(entity.getPhone())
        .mobile(entity.getMobile())
        .email(entity.getEmail())
        .locale(entity.getLocale())
        .roles(entity.getRoles())
        .enabled(entity.isEnabled())
        .loginDisabled(entity.isLoginDisabled())
        .source(entity.getSource())
        .build();
  }
}
```
