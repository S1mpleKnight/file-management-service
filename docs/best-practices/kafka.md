# Kafka

Дата проверки: 24 декабря 2026.

Стек этого репозитория: Spring Boot 4.2.1, `spring-boot-starter-kafka`, темы `ascii.export.jobs` и `ascii.export.results`.

## Официальные практики, которые относятся к этому сервису

Документация Spring Boot 4.2.1:

- стартер Kafka подключает автоконфигурацию `spring-kafka`;
- адрес брокера задают `spring.kafka.bootstrap-servers`;
- группу потребителя задают `spring.kafka.consumer.group-id`;
- отправку делает автоконфигурированный `KafkaTemplate`;
- приём делает метод с `@KafkaListener`;
- тему при старте создаёт бин `NewTopic`, если её ещё нет.

Документация Spring Kafka: сериализаторы ключа и значения задают явно, если сообщение — строка. Здесь ключ и значение — строки, JSON лежит в значении.

## Как это стыкуется с текущим API

Сервис читает JSON задачи из `ascii.export.jobs` и публикует JSON результата в `ascii.export.results`. Байты картинки в Kafka не кладутся: конвертер забирает файл по `GET /internal/exports/{exportJobId}/file`.

`spring.kafka.listener.concurrency=1`: сервис растеризует одну выгрузку за раз. Темы создаются с одной партицией и фактором репликации 1.

Обычные тесты ставят `spring.kafka.listener.auto-startup=false`. `ExportJobKafkaTest` поднимает Embedded Kafka из `spring-boot-starter-kafka-test`. Отдельный кластер для тестов не нужен.

Состояние файлов хранится в памяти одного процесса: до 32 живых файлов, TTL 15 минут.

## Источники

- Apache Kafka Support, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/messaging/kafka.html
- Testing Applications, Spring Kafka: https://docs.spring.io/spring-kafka/reference/testing.html
