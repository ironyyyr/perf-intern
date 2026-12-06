# Self-contained Local Kubernetes

Этот сценарий запускает весь учебный стенд внутри локального Kubernetes:

- `postgres`
- `kafka`
- `backend-service`
- `credit-history-stub`
- `frontend-service`
- `headlamp`

`docker-compose.yml` остается отдельным Docker-only способом запуска. Для этого Kubernetes-сценария не нужно поднимать PostgreSQL или Kafka через Docker Compose.

Kafka в этом сценарии доступна:

- внутри кластера: `kafka:9092`
- с хоста для Brok/JMeter и других нагрузочных инструментов: `localhost:30092`

## Предварительные условия

Включи Kubernetes в Docker Desktop:

```text
Docker Desktop -> Settings -> Kubernetes -> Enable Kubernetes
```

Проверь context:

```powershell
kubectl config use-context docker-desktop
kubectl cluster-info
```

## 1. Собрать Java images

В проекте уже есть корневой `Dockerfile`. Команда ниже собирает три Java-сервиса с тегом `:local`:

```powershell
docker compose build backend-service credit-history-stub frontend-service
```

Проверь images:

```powershell
docker images | Select-String "credit-service"
```

Ожидаемые images:

```text
credit-service/backend-service          local
credit-service/credit-history-stub      local
credit-service/frontend-service         local
```

## 2. Загрузить Java images в Kubernetes node

В Java-манифестах стоит `imagePullPolicy: Never`, поэтому Kubernetes берет образы из container runtime своей node.

Для Docker Desktop Kubernetes node обычно называется `desktop-control-plane`.

```powershell
cmd /c "docker save credit-service/backend-service:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"
cmd /c "docker save credit-service/credit-history-stub:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"
cmd /c "docker save credit-service/frontend-service:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"
```

Проверь, что images появились внутри node:

```powershell
docker exec desktop-control-plane ctr -n k8s.io images ls | Select-String "credit-service"
```

Если `desktop-control-plane` не найден:

```powershell
kubectl get nodes
```

Используй найденное имя node вместо `desktop-control-plane`.

## 3. Запустить инфраструктуру

```powershell
kubectl apply -f k8s-local/postgres.yaml
kubectl apply -f k8s-local/kafka.yaml
```

Дождись запуска:

```powershell
kubectl get pods
```

Проверить внешний endpoint Kafka для хоста:

```powershell
kubectl get svc kafka
```

В `PORT(S)` должен быть `30092`.

## 4. Запустить приложения

```powershell
kubectl apply -f k8s-local/backend-service.yaml
kubectl apply -f k8s-local/credit-history-stub.yaml
kubectl apply -f k8s-local/frontend-service.yaml
```

Проверка:

```powershell
kubectl get pods
kubectl get svc
```

Если менял `k8s-local/kafka.yaml` в уже запущенном стенде, перезапусти Kafka deployment:

```powershell
kubectl rollout restart deployment/kafka
kubectl rollout status deployment/kafka
```

Открыть frontend:

```text
http://localhost:30080
```

Если Docker Desktop не открыл `LoadBalancer` на `localhost`, используй fallback:

```powershell
kubectl port-forward svc/frontend-service 30080:30080
```

## Отправка сообщений в Kafka с хоста

Bootstrap server для Brok/JMeter:

```text
localhost:30092
```

Топик для предодобренных предложений:

```text
preapproved-offer
```

Пример для большого потока сообщений через Python-скрипт:

```powershell
python scripts/publish_preapproved_offers.py --bootstrap-server localhost:30092 --count 5000
```

Если скрипт не поддерживает `--bootstrap-server`, можно использовать producer CLI внутри Kafka pod:

```powershell
kubectl exec -it deployment/kafka -- /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:9092 --topic preapproved-offer
```

## 5. Запустить Headlamp UI

```powershell
kubectl apply -f k8s-local/headlamp.yaml
```

Проверка:

```powershell
kubectl get pods -n headlamp
kubectl get svc -n headlamp
```

Открыть UI:

```text
http://localhost:30090
```

Если Headlamp попросит token:

```powershell
kubectl -n headlamp create token headlamp-admin
```

Если `LoadBalancer` не открыл порт `30090`, используй fallback:

```powershell
kubectl port-forward -n headlamp svc/headlamp 30090:30090
```

Важно: `headlamp.yaml` выдает service account права `cluster-admin`. Это удобно для локального учебного стенда, но такой манифест нельзя переносить в общий или production-кластер.

## Полезные команды для стажеров

Посмотреть pod-ы:

```powershell
kubectl get pods
```

Посмотреть deployment-ы:

```powershell
kubectl get deploy
```

Посмотреть service-ы:

```powershell
kubectl get svc
```

Логи:

```powershell
kubectl logs deployment/backend-service
kubectl logs deployment/credit-history-stub
kubectl logs deployment/frontend-service
```

Масштабирование:

```powershell
kubectl scale deployment/backend-service --replicas=2
kubectl get pods
kubectl scale deployment/backend-service --replicas=1
```

Удалить pod и увидеть, как deployment создаст новый:

```powershell
kubectl delete pod -l app=backend-service
kubectl get pods
```

## Удаление стенда

```powershell
kubectl delete -f k8s-local/frontend-service.yaml
kubectl delete -f k8s-local/backend-service.yaml
kubectl delete -f k8s-local/credit-history-stub.yaml
kubectl delete -f k8s-local/kafka.yaml
kubectl delete -f k8s-local/postgres.yaml
kubectl delete -f k8s-local/headlamp.yaml
```

Если нужно удалить данные PostgreSQL:

```powershell
kubectl delete pvc postgres-data
```
# Self-contained Local Kubernetes

Этот сценарий запускает весь учебный стенд внутри локального Kubernetes:

- `postgres`
- `kafka`
- `backend-service`
- `credit-history-stub`
- `frontend-service`
- `headlamp`

`docker-compose.yml` остается отдельным Docker-only способом запуска. Для этого Kubernetes-сценария не нужно поднимать PostgreSQL или Kafka через Docker Compose.

Kafka в этом сценарии доступна:

- внутри кластера: `kafka:9092`
- с хоста (для тестовых publish-сценариев): `localhost:29092`

Kafka в этом сценарии доступна:

- внутри кластера: `kafka:9092`
- с хоста (для тестовых publish-сценариев): `localhost:29092`

## Предварительные условия

Включи Kubernetes в Docker Desktop:

```text
Docker Desktop -> Settings -> Kubernetes -> Enable Kubernetes
```

Проверь context:

```powershell
kubectl config use-context docker-desktop
kubectl cluster-info
```

## 1. Собрать Java images

В проекте уже есть корневой `Dockerfile`. Команда ниже собирает три Java-сервиса с тегом `:local`:

```powershell
docker compose build backend-service credit-history-stub frontend-service
```

Проверь images:

```powershell
docker images | Select-String "credit-service"
```

Ожидаемые images:

```text
credit-service/backend-service          local
credit-service/credit-history-stub      local
credit-service/frontend-service         local
```

## 2. Загрузить Java images в Kubernetes node

В Java-манифестах стоит `imagePullPolicy: Never`, поэтому Kubernetes берет образы из container runtime своей node.

Для Docker Desktop Kubernetes node обычно называется `desktop-control-plane`.

```powershell
cmd /c "docker save credit-service/backend-service:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"

cmd /c "docker save credit-service/credit-history-stub:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"

cmd /c "docker save credit-service/frontend-service:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"
```

Проверь, что images появились внутри node:

```powershell
docker exec desktop-control-plane ctr -n k8s.io images ls | Select-String "credit-service"
```

Если `desktop-control-plane` не найден:

```powershell
kubectl get nodes
```

Используй найденное имя node вместо `desktop-control-plane`.

## 3. Запустить инфраструктуру

```powershell
kubectl apply -f k8s-local/postgres.yaml
kubectl apply -f k8s-local/kafka.yaml
```

Дождись запуска:

```powershell
kubectl get pods
```

Проверить Kafka с хоста:

```powershell
kubectl get svc kafka
```

В норме для Kafka сервиса есть порт `29092`, через который можно подключаться с хоста.

Проверить Kafka с хоста:

```powershell
kubectl get svc kafka
```

В норме для Kafka сервиса есть порт `29092`, через который можно подключаться с хоста.

## 4. Запустить приложения

```powershell
kubectl apply -f k8s-local/backend-service.yaml
kubectl apply -f k8s-local/credit-history-stub.yaml
kubectl apply -f k8s-local/frontend-service.yaml
```

Проверка:

```powershell
kubectl get pods
kubectl get svc
```

Если ты менял `k8s-local/kafka.yaml` в уже запущенном стенде, перезапусти Kafka deployment:

```powershell
kubectl rollout restart deployment/kafka
kubectl rollout status deployment/kafka
```

Если ты менял `k8s-local/kafka.yaml` в уже запущенном стенде, перезапусти Kafka deployment:

```powershell
kubectl rollout restart deployment/kafka
kubectl rollout status deployment/kafka
```

Открыть frontend:

```text
http://localhost:30080
```

Если Docker Desktop не открыл `LoadBalancer` на `localhost`, используй fallback:

```powershell
kubectl port-forward svc/frontend-service 30080:30080
```

## Отправка сообщений в Kafka с хоста

Подключение для producer с хоста:

```text
localhost:29092
```

Пример для большого потока тестовых сообщений через Python-скрипт:

```powershell
python scripts/publish_preapproved_offers.py --bootstrap-server localhost:29092 --count 5000
```

Если скрипт не поддерживает `--bootstrap-server`, можно использовать producer CLI внутри Kafka pod:

```powershell
kubectl exec -it deployment/kafka -- /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:9092 --topic preapproved-offer
```

## Отправка сообщений в Kafka с хоста

Подключение для producer с хоста:

```text
localhost:29092
```

Пример для большого потока тестовых сообщений через Python-скрипт:

```powershell
python scripts/publish_preapproved_offers.py --bootstrap-server localhost:29092 --count 5000
```

Если скрипт не поддерживает `--bootstrap-server`, можно использовать producer CLI внутри Kafka pod:

```powershell
kubectl exec -it deployment/kafka -- /opt/kafka/bin/kafka-console-producer.sh --bootstrap-server kafka:9092 --topic preapproved-offer
```

## 5. Запустить Headlamp UI

```powershell
kubectl apply -f k8s-local/headlamp.yaml
```

Проверка:

```powershell
kubectl get pods -n headlamp
kubectl get svc -n headlamp
```

Открыть UI:

```text
http://localhost:30090
```

Если Headlamp попросит token:

```powershell
kubectl -n headlamp create token headlamp-admin
```

Если `LoadBalancer` не открыл порт `30090`, используй fallback:

```powershell
kubectl port-forward -n headlamp svc/headlamp 30090:30090
```

Важно: `headlamp.yaml` выдает service account права `cluster-admin`. Это удобно для локального учебного стенда, но такой манифест нельзя переносить в общий или production-кластер.

## Полезные команды для стажеров

Посмотреть pod-ы:

```powershell
kubectl get pods
```

Посмотреть deployment-ы:

```powershell
kubectl get deploy
```

Посмотреть service-ы:

```powershell
kubectl get svc
```

Логи:

```powershell
kubectl logs deployment/backend-service
kubectl logs deployment/credit-history-stub
kubectl logs deployment/frontend-service
```

Масштабирование:

```powershell
kubectl scale deployment/backend-service --replicas=2
kubectl get pods
kubectl scale deployment/backend-service --replicas=1
```

Удалить pod и увидеть, как deployment создаст новый:

```powershell
kubectl delete pod -l app=backend-service
kubectl get pods
```

## Удаление стенда

```powershell
kubectl delete -f k8s-local/frontend-service.yaml
kubectl delete -f k8s-local/backend-service.yaml
kubectl delete -f k8s-local/credit-history-stub.yaml
kubectl delete -f k8s-local/kafka.yaml
kubectl delete -f k8s-local/postgres.yaml
kubectl delete -f k8s-local/headlamp.yaml
```

Если нужно удалить данные PostgreSQL:

```powershell
kubectl delete pvc postgres-data
```
