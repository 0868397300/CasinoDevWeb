package sopvn.demo.core.util;


public class UserAgentUtil {

    public static String getBrowser(String ua){

        if(ua == null)
            return "Unknown";

        String browser = "Unknown";

        if(ua.contains("Edg")){
            browser = "Edge";
        }else if(ua.contains("Chrome")){
            browser = "Chrome";
        }else if(ua.contains("Firefox")){
            browser = "Firefox";
        }else if(ua.contains("Safari")){
            browser = "Safari";
        }

        String os = "Unknown";

        if(ua.contains("Windows")){
            os = "Windows";
        }else if(ua.contains("Android")){
            os = "Android";
        }else if(ua.contains("iPhone")){
            os = "iPhone";
        }else if(ua.contains("Mac OS X")){
            os = "macOS";
        }else if(ua.contains("Linux")){
            os = "Linux";
        }

        return browser + " / " + os;
    }

}