// ============================================================
// AI测试平台 - Jenkins Pipeline 执行脚本
// 用于CI/CD：拉取代码 → 编译 → 执行测试 → 生成报告 → 归档
// 技术栈：Spring Boot 3.2.5 + JDK 17 + TestNG + Allure + ExtentReports
// ============================================================

pipeline {
    agent any

    environment {
        // JDK配置（对应pom.xml中java.version=17）
        JAVA_HOME = tool name: 'jdk-17', type: 'jdk'
        // Maven配置（对应pom.xml中maven-surefire-plugin 3.2.5）
        MAVEN_HOME = tool name: 'maven-3.8', type: 'maven'
        // Allure报告目录（对应pom.xml中allure.version=2.27.0）
        ALLURE_RESULTS = 'target/allure-results'
        // UTF-8编码（对应pom.xml中-Dfile.encoding=UTF-8）
        MAVEN_OPTS = '-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -Xmx1024m'
    }

    parameters {
        // 执行环境（对应pom.xml中test.modules + Spring profiles：dev/test/staging）
        choice(name: 'ENV_CODE', choices: ['dev', 'test', 'staging'], description: '执行环境（对应application-{env}.yml）')
        // 测试模式（对应testng.xml中smoke和full分组）
        choice(name: 'TEST_MODE', choices: ['all', 'smoke', 'full'], description: '测试模式：smoke=冒烟测试，full=全量测试，all=全部')
        // 模块过滤（对应pom.xml中test.modules属性，如user,order）
        string(name: 'TEST_MODULES', defaultValue: '', description: '模块过滤（逗号分隔，留空执行所有模块）')
        // 是否跳过测试
        booleanParam(name: 'SKIP_TEST', defaultValue: false, description: '是否跳过测试执行')
    }

    stages {
        // ========== Stage 1: 拉取代码 ==========
        stage('Checkout') {
            steps {
                echo "========== 拉取代码 =========="
                checkout scm
                echo "分支: ${env.BRANCH_NAME ?: 'N/A'}"
                echo "提交: ${env.GIT_COMMIT ?: 'N/A'}"
                echo "工作目录: ${env.WORKSPACE}"
            }
        }

        // ========== Stage 2: 编译项目 ==========
        stage('Compile') {
            steps {
                echo "========== Maven编译（JDK 17 + Spring Boot 3.2.5）=========="
                script {
                    def mvnCmd = isUnix() ? "${MAVEN_HOME}/bin/mvn" : "\"${MAVEN_HOME}\\bin\\mvn.cmd\""
                    if (isUnix()) {
                        sh "${mvnCmd} clean compile -DskipTests -B"
                    } else {
                        bat "${mvnCmd} clean compile -DskipTests -B"
                    }
                }
            }
        }

        // ========== Stage 3: 执行测试 ==========
        stage('Test Execute') {
            when {
                expression { !params.SKIP_TEST }
            }
            steps {
                echo "========== 执行测试 =========="
                echo "环境: ${params.ENV_CODE}"
                echo "模式: ${params.TEST_MODE}"
                echo "模块: ${params.TEST_MODULES ?: '所有模块'}"
                script {
                    // 构建Maven参数
                    def mvnArgs = [
                        "test",
                        "-Dspring.profiles.active=${params.ENV_CODE}",
                        "-Dtest.env=${params.ENV_CODE}",
                        "-Dsurefire.suiteXmlFiles=src/test/resources/testng.xml",
                        "-Dallure.results.directory=${ALLURE_RESULTS}",
                        "-B"
                    ]
                    // 追加模块过滤参数（对应pom.xml中test.modules）
                    if (params.TEST_MODULES?.trim()) {
                        mvnArgs.add("-Dtest.modules=${params.TEST_MODULES}")
                    }
                    def mvnCmd = isUnix() ? "${MAVEN_HOME}/bin/mvn" : "\"${MAVEN_HOME}\\bin\\mvn.cmd\""
                    def fullCmd = "${mvnCmd} ${mvnArgs.join(' ')}"
                    if (isUnix()) {
                        sh fullCmd
                    } else {
                        bat fullCmd
                    }
                }
            }
            post {
                always {
                    // 收集TestNG/Surefire测试结果
                    junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true
                }
            }
        }

        // ========== Stage 4: 生成Allure报告 ==========
        stage('Allure Report') {
            when {
                expression { !params.SKIP_TEST }
            }
            steps {
                echo "========== 生成Allure报告（版本 2.27.0）=========="
                script {
                    try {
                        allure includeProperties: false,
                               jdk: '',
                               results: [[path: "${ALLURE_RESULTS}"]]
                    } catch (Exception e) {
                        echo "⚠ Allure插件未安装或报告生成失败，结果文件位于: ${ALLURE_RESULTS}"
                        echo "本地查看命令: mvn allure:serve"
                    }
                }
            }
        }

        // ========== Stage 5: ExtentReports报告 ==========
        stage('Extent Report') {
            when {
                expression { !params.SKIP_TEST }
            }
            steps {
                echo "========== ExtentReports报告（由TestNG监听器自动生成）=========="
                script {
                    if (isUnix()) {
                        sh 'echo "ExtentReports路径: target/extent-reports/" && ls -la target/extent-reports/ || echo "目录为空"'
                    } else {
                        bat 'echo ExtentReports路径: target/extent-reports/ && dir target\\extent-reports\\ 2>nul || echo 目录为空'
                    }
                }
            }
        }

        // ========== Stage 6: 打包 ==========
        stage('Package') {
            steps {
                echo "========== Maven打包（产物: ai-test-platform.jar）=========="
                script {
                    def mvnCmd = isUnix() ? "${MAVEN_HOME}/bin/mvn" : "\"${MAVEN_HOME}\\bin\\mvn.cmd\""
                    if (isUnix()) {
                        sh "${mvnCmd} package -DskipTests -B"
                    } else {
                        bat "${mvnCmd} package -DskipTests -B"
                    }
                }
            }
        }

        // ========== Stage 7: 归档产物 ==========
        stage('Archive') {
            steps {
                echo "========== 归档构建产物和报告 =========="
                // 归档Jar包（对应pom.xml中finalName: ai-test-platform）
                archiveArtifacts artifacts: 'target/ai-test-platform.jar', fingerprint: true
                // 归档测试报告
                archiveArtifacts artifacts: 'target/surefire-reports/**/*, target/allure-results/**/*, target/extent-reports/**/*', allowEmptyArchive: true
            }
        }
    }

    post {
        always {
            echo "========== Pipeline执行完成 =========="
            // Windows环境不自动清理，避免排查问题时找不到文件
            // cleanWs()
        }
        success {
            echo "✅ 构建成功！环境: ${params.ENV_CODE}，测试: ${params.SKIP_TEST ? '已跳过' : '已执行'}"
        }
        failure {
            echo "❌ 构建失败！请检查 Console Output 日志"
            echo "常见问题："
            echo "  - 数据库连接失败：检查 MySQL 是否启动，库 ai_test_platform 是否存在"
            echo "  - Maven编译失败：检查 JDK 17 和 Maven 3.9 是否正确配置"
            echo "  - 测试执行失败：查看 target/surefire-reports/ 下的详细报告"
        }
        cleanup {
            cleanWs()
        }
    }
}
