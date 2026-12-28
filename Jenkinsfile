pipeline {
  agent any

  environment {
        DEPLOY_DIR = '/home/lexert/_projects/Prompter/build/libs'
        JAR_NAME   = 'prompter.jar'
        JAVA_BIN   = '/usr/lib/jvm/temurin-25-jdk-amd64/bin/java'
  }

  stages {
    stage('Checkout') {
      steps { checkout scm }
    }
    stage('Build') {
      steps {
        sh 'chmod +x gradlew'
        sh './gradlew assemble'
      }
    }
    stage('Test') {
      steps {
        sh 'cp /home/lexert/env/prompter/.env ./.env'
        sh './gradlew test --rerun-tasks'
      }
      post { always { junit 'build/test-results/test/**/*.xml' } }
    }
    stage('Package') {
      steps { sh './gradlew bootJar' }
    }
        stage('Deploy to Production') {
            steps {
                sh """
                  rm -rf ${DEPLOY_DIR}/app
                  ${JAVA_BIN} -Djarmode=tools -jar build/libs/${JAR_NAME} extract --destination ${DEPLOY_DIR}/app
                  sudo systemctl restart prompter.service
                """
            }
        }
    }
  post {
    success { echo 'Pipeline succeeded.' }
    failure { echo 'Pipeline failed.' }
  }
}