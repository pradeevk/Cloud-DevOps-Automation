import jenkins.model.Jenkins
import hudson.model.User
import hudson.security.HudsonPrivateSecurityRealm

def user = User.get("admin")
user.addProperty(HudsonPrivateSecurityRealm.Details.fromPlainPassword(new String("MTIzNDU=".decodeBase64())))
user.save()
println("ADMIN_PASSWORD_RESET_SUCCESS")