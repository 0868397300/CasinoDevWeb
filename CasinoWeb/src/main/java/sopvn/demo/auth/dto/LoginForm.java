package sopvn.demo.auth.dto;

import jakarta.validation.constraints.NotBlank;

public class LoginForm {

    @NotBlank(message = "Vui lòng nhập username hoặc email")
    private String loginKey;

    @NotBlank(message = "Vui lòng nhập mật khẩu")
    private String password;

    public String getLoginKey() {
        return loginKey;
    }

    public void setLoginKey(String loginKey) {
        this.loginKey = loginKey;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
