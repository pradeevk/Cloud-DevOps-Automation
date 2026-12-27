pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 30, unit: 'MINUTES')
    }

    environment {
        IMAGE_NAME = 'devops-platform'
        IMAGE_TAG = 'latest'
    }

    stages {
        stage('Checkout') {
            steps {
                echo 'Source code checked out from GitHub'
            }
        }

        stage('Build') {
            steps {
                dir('Backend') {
                    sh 'chmod +x mvnw'
                    sh './mvnw -B clean compile'
                }
            }
        }

        stage('Test') {
            steps {
                dir('Backend') {
                    sh './mvnw -B test'
                }
            }
        }

        stage('Package') {
            steps {
                dir('Backend') {
                    sh './mvnw -B package -DskipTests'
                }
            }
        }

        stage('Docker Build') {
            steps {
                sh 'docker build -t $IMAGE_NAME:$IMAGE_TAG Backend'
            }
        }

        stage('Docker Verify') {
            steps {
                sh 'docker images $IMAGE_NAME'
            }
        }
    }

    post {
        always {
            junit testResults: 'Backend/target/surefire-reports/*.xml', allowEmptyResults: true
        }

        success {
            archiveArtifacts artifacts: 'Backend/target/*.jar', fingerprint: true
            echo 'CI pipeline completed successfully'
        }

        failure {
            echo 'Pipeline failed. Check the stage logs.'
        }
    }
}
