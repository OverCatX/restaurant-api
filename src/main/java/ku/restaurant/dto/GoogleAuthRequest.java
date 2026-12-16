package ku.restaurant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class GoogleAuthRequest {

    @NotBlank(message = "Credential is mandatory")
    @Size(max = 4096, message = "Credential is too long")
    private String credential;

    public String getCredential() {
        return credential;
    }

    public void setCredential(String credential) {
        this.credential = credential;
    }
}
