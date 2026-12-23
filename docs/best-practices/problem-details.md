# Problem Details

Дата проверки: 24 декабря 2026.

Стек этого репозитория: `spring.mvc.problemdetails.enabled=true`, ответы ошибок `application/problem+json`.

## RFC 9457

Problem Details for HTTP APIs задаёт JSON-объект с полями `type`, `title`, `status`, `detail`, `instance`. Media type — `application/problem+json`. Язык человекочитаемых строк можно выбирать по `Accept-Language`.

Спецификация советует не подменять смысл стандартных HTTP-статусов собственным форматом ошибки, если Problem Details уже подходит.

## Spring Framework и Spring Boot

Spring Framework поддерживает RFC 9457 через `ProblemDetail`, `ErrorResponse` и `ResponseEntityExceptionHandler`.

`ProblemDetail` из `@ExceptionHandler` или mapping-метода отдаётся как `application/problem+json`. Поле `status` задаёт HTTP-статус.

Чтобы встроенные исключения Spring MVC тоже шли в этом формате, `@ControllerAdvice` расширяет `ResponseEntityExceptionHandler`.

В Spring Boot свойство `spring.mvc.problemdetails.enabled=true` само настраивает обработчик для встроенных исключений. Если свой обработчик перехватывает то же встроенное исключение, его порядок должен быть раньше обработчика Boot с порядком 0.

Начиная со Spring Framework 7.1 поле `instance` больше не заполняется путём запроса автоматически.

## Локализация и безопасный текст

Документация Spring Framework называет хорошей практикой настраивать тексты Problem Details для исключений MVC, чтобы не раскрывать детали реализации. `ResponseEntityExceptionHandler` берёт `type`, `title` и `detail` из `MessageSource`.

В этом сервисе HTTP-ответ берёт locale из `Accept-Language`, запасной язык — `en`. Тексты лежат в `messages.properties`. Клиенту отдают заранее заданные `title` и `detail`, без стека исключения. Kafka-результат при ошибке использует английские тексты.

Тот же набор полей `title`, `detail` и `status` уходит в Kafka-результат при `FAILED`. Полное хранилище даёт статус 409 и код `store-full`.

Secure Coding Guidelines for Java SE: внутренние исключения санитизируют до передачи наружу; тип и текст исключения могут раскрыть лишнее.

## Источники

- RFC 9457: https://www.rfc-editor.org/rfc/rfc9457.html
- Error Responses, Spring Framework: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html
- Servlet Web Applications, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/web/servlet.html
- Secure Coding Guidelines for Java SE, Guideline 2-1: https://www.oracle.com/java/technologies/javase/seccodeguide.html
