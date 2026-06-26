package Mytest;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

import static io.restassured.RestAssured.given;

/**
 * 微信公众号 access_token 获取与全局变量提取 演示
 *
 * 流程：
 * 1. 调用微信API获取 access_token
 * 2. 从响应中提取 access_token 值
 * 3. 存入全局变量映射，模拟后续用例引用
 *
 * 运行方式：直接运行 main 方法
 */
public class WeChatTokenFlowDemo {

    private static final Logger log = LoggerFactory.getLogger(WeChatTokenFlowDemo.class);

    public static void main(String[] args) {
        // ---------------------------------------------------------------
        // 第一步：调用微信API获取 access_token
        // ---------------------------------------------------------------
        String url = "https://api.weixin.qq.com/cgi-bin/token" +
                "?grant_type=client_credential" +
                "&appid=wxfcfee158bc2b1d6b" +
                "&secret=f85b149b1fd5358d083449bc06a29731";

        log.info("正在请求微信API获取access_token...");
        log.info("请求URL: {}", url);

        Response response = given()
                .contentType("application/json")
                .when()
                .get(url)
                .then()
                .extract()
                .response();

        String responseBody = response.getBody().asString();
        int statusCode = response.getStatusCode();

        log.info("响应状态码: {}", statusCode);
        log.info("响应体: {}", responseBody);

        if (statusCode != 200) {
            log.error("请求失败，终止流程");
            return;
        }

        // ---------------------------------------------------------------
        // 第二步：从响应中提取 access_token
        // ---------------------------------------------------------------
        // 使用 Jayway JsonPath 直接从响应体字符串解析
        String accessToken = com.jayway.jsonpath.JsonPath.read(responseBody, "$.access_token");
        Integer expiresIn = com.jayway.jsonpath.JsonPath.read(responseBody, "$.expires_in");

        log.info("提取到 access_token: {}", accessToken);
        log.info("过期时间: {} 秒", expiresIn);

        // ---------------------------------------------------------------
        // 第三步：存入全局变量映射（模拟测试引擎中的 globalVars）
        // ---------------------------------------------------------------
        Map<String, String> globalVars = new HashMap<>();
        globalVars.put("wechat_access_token", accessToken);
        globalVars.put("wechat_expires_in", String.valueOf(expiresIn));

        log.info("已存入全局变量:");
        log.info("${{}} = {}", "wechat_access_token", globalVars.get("wechat_access_token"));
        log.info("${{}} = {}", "wechat_expires_in", globalVars.get("wechat_expires_in"));

        // ---------------------------------------------------------------
        // 第四步：模拟后续用例使用全局变量（占位符替换）
        // ---------------------------------------------------------------
        // 模拟后续接口的请求URL，使用了 ${wechat_access_token}
        String nextRequestUrl = "https://api.weixin.qq.com/cgi-bin/user/info?access_token=${wechat_access_token}&openid=oXXXXX";

        // 执行占位符替换（与 TestExecuteServiceImpl.replacePlaceholders 逻辑一致）
        String finalUrl = nextRequestUrl;
        for (Map.Entry<String, String> entry : globalVars.entrySet()) {
            finalUrl = finalUrl.replace("${" + entry.getKey() + "}", entry.getValue());
        }

        log.info("后续接口URL（已替换占位符）:");
        log.info("{}", finalUrl);

        log.info("========================================");
        log.info("流程验证通过！后续用例可直接使用 ${{}} 引用 access_token", "wechat_access_token");
        log.info("========================================");
    }
}
