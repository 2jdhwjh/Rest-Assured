package Mytest;

import cn.hutool.core.io.FileUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

/**
 * 豆包大模型API测试类 - 读取本地JSON文件并传入模型识别
 * 直接运行main方法即可，不依赖Spring容器
 */
public class AiApiTest {

    // ==================== 配置区：请替换为你自己的真实配置 ====================
    // 豆包（火山引擎方舟）配置
    private static final String DOUBAO_API_URL = "https://ark.cn-beijing.volces.com/api/v3/chat/completions";
    private static final String DOUBAO_API_KEY = "ark-30ffa6cf-835c-4a0a-9fbb-ee992db26798-a3be0";
    private static final String DOUBAO_MODEL = "ep-20260616153022-4qglx";

    // 本地JSON文件绝对路径
    private static final String JSON_FILE_PATH = "D:/Desktop/getwork/RestAssured-master/test_api_files/jsonplaceholder.json";

    // 提示词前缀：告诉模型要做什么
    private static final String PROMPT_PREFIX = "请识别下面的JSON接口文档内容，列出所有接口的路径、请求方式和对应的功能：\n\n";

    public static void main(String[] args) {
        System.out.println("========== 开始测试：读取本地JSON文件并调用豆包识别 ==========");

        // 1. 读取本地JSON文件内容
        String fileContent;
        try {
            fileContent = FileUtil.readUtf8String(JSON_FILE_PATH);
            System.out.println("✅ JSON文件读取成功，文件内容长度：" + fileContent.length() + " 字符");
        } catch (Exception e) {
            System.err.println("❌ JSON文件读取失败，请检查路径是否正确");
            System.err.println("错误信息：" + e.getMessage());
            return;
        }

        // 2. 拼接完整提示词
        String fullPrompt = PROMPT_PREFIX + fileContent;

        // 3. 调用大模型识别解析
        testChatCompletion(DOUBAO_API_URL, DOUBAO_API_KEY, DOUBAO_MODEL, fullPrompt);
    }

    /**
     * 通用Chat Completions接口调用方法
     */
    private static void testChatCompletion(String apiUrl, String apiKey, String modelName, String prompt) {
        try {
            // 构造标准请求体
            JSONObject requestBody = JSONUtil.createObj();
            requestBody.set("model", modelName);
            requestBody.set("temperature", 0.7);
            requestBody.set("max_tokens", 2048);

            JSONArray messages = new JSONArray();
            JSONObject userMessage = new JSONObject();
            userMessage.set("role", "user");
            userMessage.set("content", prompt);
            messages.add(userMessage);
            requestBody.set("messages", messages);

            // 发送POST请求
            HttpResponse response = HttpRequest.post(apiUrl)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .body(requestBody.toString())
                    .timeout(60000)
                    .execute();

            // 解析结果
            int httpStatus = response.getStatus();
            String responseBody = response.body();

            System.out.println("\nHTTP响应状态码：" + httpStatus);

            if (httpStatus == 200) {
                JSONObject respJson = JSONUtil.parseObj(responseBody);
                String replyContent = respJson.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getStr("content");

                System.out.println("✅ 接口调用成功，模型识别结果：");
                System.out.println("----------------------------------------");
                System.out.println(replyContent);
                System.out.println("----------------------------------------");
            } else {
                System.out.println("❌ 接口调用失败");
                System.out.println("错误详情：" + responseBody);
            }

        } catch (Exception e) {
            System.out.println("❌ 请求发生异常：" + e.getMessage());
            e.printStackTrace();
        }
    }
}