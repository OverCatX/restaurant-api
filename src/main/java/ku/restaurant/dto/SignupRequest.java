package ku.restaurant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class SignupRequest {

    @NotBlank(message = "Username is mandatory")
    @Size(min = 4, max = 50, message = "Username must be 4-50 characters in length")
    @Pattern(regexp = "^[a-zA-Z0-9._-]+$",
             message = "Username can only contain letters, digits, '.', '_' and '-'")
    private String username;

    @NotBlank(message = "Password is mandatory")
    @Size(min = 8, max = 128, message = "Password must be 8-128 characters in length")
    private String password;

    @NotBlank(message = "Name is mandatory")
    @Size(max = 100, message = "Name must be at most 100 characters")
    @Pattern(regexp = "^[a-zA-Z]+( [a-zA-Z]+)*$",
             message = "Name can only contain letters (and single spaces between words)")
    private String name;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
