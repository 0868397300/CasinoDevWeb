package sopvn.demo.core.dto;

public class ChangeRoleRequest {
	 private String username;
	    private Long roleId;

	    public String getUsername() {
	        return username;
	    }

	    public void setUsername(String username) {
	        this.username = username;
	    }

	    public Long getRoleId() {
	        return roleId;
	    }

	    public void setRoleId(Long roleId) {
	        this.roleId = roleId;
	    }
}
