# Local Kubernetes

> Рекомендуемый учебный Kubernetes-сценарий находится в `k8s-local/`.
> Он самодостаточный: PostgreSQL, Kafka, Java-сервисы и Headlamp запускаются внутри Kubernetes.
> Этот каталог оставлен как черновой/гибридный вариант для экспериментов.

Эти манифесты позволяют запускать `frontend-service`, `backend-service` и `credit-history-stub` в локальном Kubernetes на Docker Desktop, не ломая текущий запуск через `docker-compose`.

Для управления локальным кластером добавлен Headlamp UI.

## Что остается в Docker

Пока в Kubernetes выносятся только Java-сервисы.

`PostgreSQL` и `Kafka` продолжают жить в Docker и доступны с хоста:
- PostgreSQL: `localhost:29093`
- Kafka: `localhost:29092`
- Kafka listener для pod-ов Kubernetes: `host.docker.internal:29094`

Из pod-ов доступ к Docker-инфраструктуре идет через `host.docker.internal`.

## Предварительные условия

1. Включи Kubernetes в Docker Desktop:

```text
Docker Desktop -> Settings -> Kubernetes -> Enable Kubernetes
```

2. Проверь, что выбран локальный context:

```powershell
kubectl config use-context docker-desktop
kubectl cluster-info
```

3. Подними Docker-стенд инфраструктуры:

```powershell
docker compose up -d postgres kafka
```

Если Kafka уже была запущена до добавления Kubernetes listener `29094`, пересоздай контейнер:

```powershell
docker compose up -d --force-recreate kafka
```

4. Собери локальные Docker images.

В проекте уже есть корневой `Dockerfile`; `docker compose build` использует его target-стадии и собирает три Java-сервиса с тегом `:local`:

```powershell
docker compose build backend-service credit-history-stub frontend-service
```

Проверь, что images появились:

```powershell
docker images | Select-String "credit-service"
```

Ожидаемые images:

```text
credit-service/backend-service          local
credit-service/credit-history-stub      local
credit-service/frontend-service         local
```

5. Загрузи images в Kubernetes node.

В манифестах стоит `imagePullPolicy: Never`, поэтому kubelet не пытается скачать images из registry и ищет их внутри container runtime ноды Kubernetes. Если пропустить этот шаг, pod-ы могут упасть с ошибкой:

```text
Container image "credit-service/backend-service:local" is not present with pull policy of Never
```

Для Docker Desktop Kubernetes в этом проекте node называется `desktop-control-plane`. Это видно в `kubectl describe pod` в строке `Successfully assigned ... to desktop-control-plane`.

Загрузить images можно через pipe прямо в container runtime ноды. Для Windows PowerShell используем `cmd /c`, чтобы бинарный tar-поток от `docker save` не ломался:

```powershell
cmd /c "docker save credit-service/backend-service:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"

cmd /c "docker save credit-service/credit-history-stub:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"

cmd /c "docker save credit-service/frontend-service:local | docker exec -i desktop-control-plane ctr -n k8s.io images import -"
```

Проверить, что images появились внутри Kubernetes node:

```powershell
docker exec desktop-control-plane ctr -n k8s.io images ls | Select-String "credit-service"
```

Если `docker exec` пишет, что контейнер `desktop-control-plane` не найден, проверь имя node:

```powershell
kubectl get nodes
```

И используй это имя вместо `desktop-control-plane` в командах `docker exec`.

## Запуск Java-сервисов

```powershell
kubectl apply -f k8s/backend-service.yaml
kubectl apply -f k8s/credit-history-stub.yaml
kubectl apply -f k8s/frontend-service.yaml
```

Если манифесты уже были применены раньше, после изменения env/service-настроек перезапусти deployment-ы:

```powershell
kubectl rollout restart deployment/backend-service
kubectl rollout restart deployment/credit-history-stub
kubectl rollout restart deployment/frontend-service
```

## Проверка

```powershell
kubectl get pods
kubectl get svc
```

В Docker Desktop Kubernetes сервисы должны получить `TYPE=LoadBalancer` и `EXTERNAL-IP=localhost`.

Если pod уже был создан до загрузки image и остался в `ErrImageNeverPull`, пересоздай его:

```powershell
kubectl delete pod -l app=backend-service
kubectl delete pod -l app=credit-history-stub
kubectl delete pod -l app=frontend-service
```

После этого снова проверь:

```powershell
kubectl get pods
```

## Доступ к сервисам

Основной способ для Docker Desktop Kubernetes:

- frontend-service: `http://localhost:30080`
- backend-service: `http://localhost:30081`
- credit-history-stub: `http://localhost:30082`

Если `LoadBalancer` по какой-то причине не открыл порт на `localhost`, используй `port-forward`:

```powershell
kubectl port-forward svc/frontend-service 30080:30080
```

Для backend и stub аналогично:

```powershell
kubectl port-forward svc/backend-service 30081:30081
kubectl port-forward svc/credit-history-stub 30082:30082
```

## Headlamp UI

Headlamp - простая web UI для просмотра pod-ов, deployment-ов, service-ов, логов и событий в локальном Kubernetes.

Применить UI:

```powershell
kubectl apply -f k8s/headlamp.yaml
```

Дождаться запуска:

```powershell
kubectl get pods -n headlamp
kubectl get svc -n headlamp
```

Открыть UI:

```text
http://localhost:30090
```

Если порт `30090` не открылся через `LoadBalancer`, используй fallback:

```powershell
kubectl port-forward -n headlamp svc/headlamp 30090:30090
```

Если Headlamp попросит token, получи его так:

```powershell
kubectl -n headlamp create token headlamp-admin
```

Скопируй token в форму входа Headlamp.

Альтернативный способ получить token из созданного secret:

```powershell
[Text.Encoding]::UTF8.GetString([Convert]::FromBase64String((kubectl -n headlamp get secret headlamp-admin-token -o jsonpath='{.data.token}')))
```

Важно: `k8s/headlamp.yaml` выдает service account права `cluster-admin`. Это удобно для локального учебного Docker Desktop Kubernetes, но такой манифест нельзя переносить в общий или production-кластер.

## Логи

```powershell
kubectl logs deployment/frontend-service
kubectl logs deployment/backend-service
kubectl logs deployment/credit-history-stub
```

Для Headlamp:

```powershell
kubectl logs -n headlamp deployment/headlamp
```

## Масштабирование

```powershell
kubectl scale deployment/backend-service --replicas=2
kubectl scale deployment/credit-history-stub --replicas=2
```

## Удаление

Удалить Java-сервисы:

```powershell
kubectl delete -f k8s/frontend-service.yaml
kubectl delete -f k8s/backend-service.yaml
kubectl delete -f k8s/credit-history-stub.yaml
```

Удалить Headlamp UI:

```powershell
kubectl delete -f k8s/headlamp.yaml
```
