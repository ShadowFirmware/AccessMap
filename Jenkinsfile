// Pipeline de AccessMap en el servidor compartido del equipo.
// Despliega según la rama: "test" -> entorno de pruebas, "prod" -> producción. Otras ramas no despliegan.
// Sirve para un job "Multibranch Pipeline" o para dos jobs "Pipeline" (uno por rama).
//
// Credenciales en Jenkins (tipo Secret file, con el .env de cada entorno; ver .env.example):
//   accessmap-test-env  /  accessmap-prod-env
//
// Reglas del servidor compartido: el nombre del proyecto Compose sale del .env (COMPOSE_PROJECT_NAME),
// así "down" solo toca los contenedores de AccessMap. Nada de limpiezas globales (prune) ni --remove-orphans.
pipeline {
    agent any

    options {
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '10'))
        timeout(time: 40, unit: 'MINUTES')
    }

    // Webhook de GitHub -> http://<servidor>:8080/github-webhook/
    triggers {
        githubPush()
    }

    environment {
        COMPOSE_FILE = 'docker-compose.yml'
    }

    stages {
        stage('Entorno') {
            steps {
                script {
                    def branch = env.BRANCH_NAME ?: (env.GIT_BRANCH ?: '').replaceFirst(/^origin\//, '')
                    if (branch in ['test', 'prod']) {
                        env.DEPLOY_ENV = branch
                        // Las pruebas corren en el pipeline de test; prod solo recibe código que ya pasó por ahí.
                        // Construir prod sin pruebas evita quedarse sin memoria en el servidor compartido (1.9 GB, sin swap).
                        env.BACK_BUILD_ARGS = (branch == 'prod') ? '--build-arg SKIP_TESTS=true' : ''
                        echo "Rama ${branch}: se despliega el entorno ${branch}"
                    } else {
                        env.DEPLOY_ENV = ''
                        echo "Rama '${branch}': no se despliega (solo test y prod)"
                    }
                }
            }
        }

        stage('Parar servicios') {
            when { expression { env.DEPLOY_ENV } }
            steps {
                withCredentials([file(credentialsId: "accessmap-${env.DEPLOY_ENV}-env", variable: 'ENV_FILE')]) {
                    sh 'docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" down'
                }
            }
        }

        stage('Eliminar imágenes') {
            when { expression { env.DEPLOY_ENV } }
            steps {
                // Solo las imágenes de este proyecto Compose.
                withCredentials([file(credentialsId: "accessmap-${env.DEPLOY_ENV}-env", variable: 'ENV_FILE')]) {
                    sh '''
                        for IMAGE in $(docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" config --images | sort -u); do
                            echo "Eliminando imagen $IMAGE"
                            docker rmi "$IMAGE" || true
                        done
                    '''
                }
            }
        }

        stage('Construir y probar') {
            when { expression { env.DEPLOY_ENV } }
            steps {
                // En test el build del backend corre las pruebas (mvn package); si fallan, no se despliega.
                // En prod se omiten (BACK_BUILD_ARGS) porque ya pasaron en test.
                withCredentials([file(credentialsId: "accessmap-${env.DEPLOY_ENV}-env", variable: 'ENV_FILE')]) {
                    // Un servicio a la vez: el servidor compartido tiene poca memoria.
                    sh 'docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" build --no-cache $BACK_BUILD_ARGS accessmap-back'
                    sh 'docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" build --no-cache accessmap-front'
                }
            }
        }

        stage('Levantar servicios') {
            when { expression { env.DEPLOY_ENV } }
            steps {
                withCredentials([file(credentialsId: "accessmap-${env.DEPLOY_ENV}-env", variable: 'ENV_FILE')]) {
                    sh 'docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" up -d'
                }
            }
        }

        stage('Verificar') {
            when { expression { env.DEPLOY_ENV } }
            steps {
                // Espera a que el healthcheck de la API reporte "healthy" (máx. ~5 min).
                sh '''
                    NAME="accessmap-servicios-$DEPLOY_ENV"
                    for i in $(seq 1 60); do
                        STATUS=$(docker inspect -f '{{.State.Health.Status}}' "$NAME" 2>/dev/null || echo none)
                        echo "api: $STATUS"
                        [ "$STATUS" = "healthy" ] && exit 0
                        sleep 5
                    done
                    docker logs --tail 80 "$NAME"
                    exit 1
                '''
            }
        }
    }

    post {
        success {
            echo "AccessMap (${env.DEPLOY_ENV ?: 'sin despliegue'}) listo."
        }
    }
}
