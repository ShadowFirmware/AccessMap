// Pipeline de AccessMap.
// Despliega según la rama: "test" -> entorno de pruebas, "prod" -> producción. Otras ramas no despliegan.
// Sirve tanto para un job "Multibranch Pipeline" como para dos jobs "Pipeline" (uno por rama).
//
// Credenciales necesarias en Jenkins:
//   - accessmap-env-test / accessmap-env-prod : Secret file con el .env de cada entorno (ver .env.example)
//   - github-credentials                      : usuario + token de GitHub (se elige en la configuración del job)
pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 30, unit: 'MINUTES')
    }

    // Webhook de GitHub -> http://<ip-ec2>:8080/github-webhook/
    triggers {
        githubPush()
    }

    environment {
        APP = 'accessmap'
    }

    stages {
        stage('Entorno') {
            steps {
                script {
                    def branch = env.BRANCH_NAME ?: (env.GIT_BRANCH ?: '').replaceFirst(/^origin\//, '')
                    if (branch in ['test', 'prod']) {
                        env.APP_ENV = branch
                        echo "Rama ${branch}: se despliega el entorno ${branch}"
                    } else {
                        env.APP_ENV = ''
                        echo "Rama '${branch}': no se despliega (solo test y prod)"
                    }
                }
            }
        }

        stage('Preparar .env') {
            when { expression { env.APP_ENV } }
            steps {
                withCredentials([file(credentialsId: "${APP}-env-${APP_ENV}", variable: 'ENV_FILE')]) {
                    sh 'cp "$ENV_FILE" .env && chmod 600 .env'
                }
            }
        }

        stage('Construir y probar') {
            when { expression { env.APP_ENV } }
            steps {
                // El build del backend corre las pruebas (mvn package); si fallan, no se despliega.
                sh 'docker compose --env-file .env -p "$APP-$APP_ENV" build'
            }
        }

        stage('Desplegar') {
            when { expression { env.APP_ENV } }
            steps {
                sh 'docker network inspect proxy-net > /dev/null 2>&1 || docker network create proxy-net'
                sh 'docker compose --env-file .env -p "$APP-$APP_ENV" up -d --remove-orphans'
            }
        }

        stage('Verificar') {
            when { expression { env.APP_ENV } }
            steps {
                // Espera a que el healthcheck del backend reporte "healthy" (máx. ~5 min).
                sh '''
                    for i in $(seq 1 60); do
                        status=$(docker inspect -f '{{.State.Health.Status}}' "$APP-api-$APP_ENV" 2>/dev/null || echo none)
                        echo "api: $status"
                        [ "$status" = "healthy" ] && exit 0
                        sleep 5
                    done
                    docker logs --tail 80 "$APP-api-$APP_ENV"
                    exit 1
                '''
            }
        }
    }

    post {
        always {
            sh 'rm -f .env'
            sh 'docker image prune -f > /dev/null || true'
        }
        success {
            echo "AccessMap (${env.APP_ENV ?: 'sin despliegue'}) listo."
        }
    }
}
