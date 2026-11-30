package edu.itc.shop.web.dto;

import java.util.Set;

import edu.itc.shop.domain.Role;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record ChangeRolesRequest(@NotEmpty Set<@NotNull Role> roles) {
}
