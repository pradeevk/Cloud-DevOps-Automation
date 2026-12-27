
pipeline {
    agent any

    options {
        timestamps()
        timeout(time: 20, unit: 'MINUTES')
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
                    sh 'mvn -B clean compile'
                }
            }
        }

        stage('Test') {
            steps {
                dir('Backend') {
                    sh 'mvn -B test'
                }
            }
        }

        stage('Package') {
            steps {
                dir('Backend') {
                    sh 'mvn -B package -DskipTests'
                }
            }
        }
    }

    post {
        always {
            junit testResults: 'Backend/target/surefire-reports/*.xml', allowEmptyResults: true
        }

        success {
            archiveArtifacts artifacts: 'Backend/target/*.jar', fingerprint: true
            echo 'Build, tests and packaging completed successfully'
        }

        failure {
            echo 'Pipeline failed. Check the stage logs.'
        }
    }
}
