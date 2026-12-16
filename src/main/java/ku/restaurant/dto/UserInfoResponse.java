package ku.restaurant.dto;

// Lab 8 homework: role is included so the frontend can show different menus for users and admins
public class UserInfoResponse {

    private String username;
    private String name;
    private String role;

    public UserInfoResponse(String username, String name, String role) {
        this.username = username;
        this.name = name;
        this.role = role;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }
}
