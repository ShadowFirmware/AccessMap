// Pipeline de AccessMap en el servidor compartido del equipo.
// Despliega según la rama: "test" -> entorno de pruebas, "prod" -> producción. Otras ramas no despliegan.
// Sirve para dos jobs "Pipeline" (uno por rama) o para un "Multibranch Pipeline".
//
// Las imágenes NO se construyen aquí: el servidor (1.9 GB, sin swap) se quedaba sin memoria al compilar
// y el sistema mataba a Jenkins. GitHub Actions (.github/workflows/imagenes.yml) construye, corre las
// pruebas y publica en GHCR con el commit como etiqueta; este pipeline espera esa imagen, la descarga y
// la levanta. Si las pruebas fallan en Actions, la imagen nunca aparece y aquí no se despliega nada.
//
// Credenciales en Jenkins:
//   accessmap-test-env / accessmap-prod-env  (Secret file con el .env de cada entorno; ver .env.example)
//   ghcr-accessmap                           (Username with password: usuario de GitHub + token con read:packages)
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
        COMPOSE_FILE   = 'docker-compose.yml'
        IMAGE_REGISTRY = 'ghcr.io/shadowfirmware'
    }

    stages {
        stage('Entorno') {
            steps {
                script {
                    def branch = env.BRANCH_NAME ?: (env.GIT_BRANCH ?: '').replaceFirst(/^origin\//, '')
                    if (branch in ['test', 'prod']) {
                        env.DEPLOY_ENV = branch
                        env.IMAGE_TAG = env.GIT_COMMIT
                        echo "Rama ${branch}: se despliega el entorno ${branch} con las imágenes ${env.IMAGE_TAG}"
                    } else {
                        env.DEPLOY_ENV = ''
                        echo "Rama '${branch}': no se despliega (solo test y prod)"
                    }
                }
            }
        }

        stage('Descargar imágenes') {
            when { expression { env.DEPLOY_ENV } }
            steps {
                // Espera a que GitHub Actions termine de construir y probar este commit (máx. ~20 min).
                withCredentials([
                    file(credentialsId: "accessmap-${env.DEPLOY_ENV}-env", variable: 'ENV_FILE'),
                    usernamePassword(credentialsId: 'ghcr-accessmap', usernameVariable: 'GHCR_USER', passwordVariable: 'GHCR_TOKEN')
                ]) {
                    sh '''
                        echo "$GHCR_TOKEN" | docker login ghcr.io -u "$GHCR_USER" --password-stdin
                        for i in $(seq 1 60); do
                            if docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" pull --quiet; then
                                echo "Imágenes $IMAGE_TAG descargadas"
                                exit 0
                            fi
                            echo "Imágenes $IMAGE_TAG aún no publicadas (GitHub Actions construyendo y probando)... intento $i/60"
                            sleep 20
                        done
                        echo "No apareció la imagen de este commit: revisa el workflow 'Imágenes Docker' en GitHub Actions"
                        exit 1
                    '''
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

        stage('Levantar servicios') {
            when { expression { env.DEPLOY_ENV } }
            steps {
                withCredentials([file(credentialsId: "accessmap-${env.DEPLOY_ENV}-env", variable: 'ENV_FILE')]) {
                    sh 'docker compose -f "$COMPOSE_FILE" --env-file "$ENV_FILE" up -d --no-build'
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

        stage('Eliminar imágenes anteriores') {
            when { expression { env.DEPLOY_ENV } }
            steps {
                // Solo imágenes de AccessMap con otra etiqueta. Las que use un contenedor (p. ej. la API del
                // otro entorno) Docker se niega a borrarlas, por eso el "|| true".
                sh '''
                    for REPO in "$IMAGE_REGISTRY/accessmap-back" "$IMAGE_REGISTRY/accessmap-front-$DEPLOY_ENV"; do
                        for IMAGE in $(docker images "$REPO" --format '{{.Repository}}:{{.Tag}}' | grep -v ":$IMAGE_TAG\\$"); do
                            docker rmi "$IMAGE" >/dev/null 2>&1 && echo "Eliminada $IMAGE" || true
                        done
                    done
                '''
            }
        }
    }

    post {
        always {
            sh 'docker logout ghcr.io >/dev/null 2>&1 || true'
        }
        success {
            echo "AccessMap (${env.DEPLOY_ENV ?: 'sin despliegue'}) listo."
        }
    }
}
