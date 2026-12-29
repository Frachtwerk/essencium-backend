# User

`essencium-backend` has no concrete user entity; earlier separate model artifacts (`essencium-sequence-model` etc.) no longer exist. The development application implements the user with `Long` IDs in these classes:

| Class                | Extends / implements                                                                  |
| -------------------- | ------------------------------------------------------------------------------------- |
| `User`               | `AbstractBaseUser<Long>`, declares `id` (sequence `hibernate_sequence`), `phone`, `mobile` |
| `UserRepository`     | `BaseUserRepository<User, Long>`                                                      |
| `UserDto`            | `BaseUserDto<Long>`                                                                   |
| `UserRepresentation` | `ModelRepresentation`, with the fields returned by the API                            |
| `UserAssembler`      | `AbstractRepresentationAssembler<User, UserRepresentation>`, annotated `@Primary`     |
| `UserService`        | `AbstractUserService<User, EssenciumUserDetails<Long>, Long, UserDto>`                |
| `UserController`     | `AbstractUserController<User, EssenciumUserDetails<Long>, UserRepresentation, UserDto, BaseUserSpec<User, Long>, Long>`, mapped to `/v1/users` |

`essencium-backend-development-uuid` contains the same classes with `UUID` IDs. How to add fields such as `phone` and let users update them is described in [Own User](../started/user/ownuser.md).
