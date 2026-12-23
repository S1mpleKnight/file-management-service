# Spring Web MVC

Дата проверки: 24 декабря 2026.

Стек этого репозитория: `spring-boot-starter-webmvc`, контроллер `GET /internal/exports/{exportJobId}/file`.

## Контроллеры

Spring Boot описывает servlet-приложение так: `@RestController` обрабатывает HTTP, методы помечают mapping-аннотациями вроде `@GetMapping`. Зависимости контроллера внедряют через конструктор.

Текущий контракт:

- путь `/internal/exports/{exportJobId}/file`;
- успешный ответ — байты изображения с `Content-Type` и `Content-Disposition: attachment`;
- отсутствующий или истёкший файл — 404 Problem Details.

Этот HTTP-путь внутренний: его вызывает соседний `ascii-image-converter`. Меняйте mapping только вместе с контрактом API и тестами.

## Ошибки MVC

Встроенные исключения Spring MVC реализуют `ErrorResponse` и могут отдавать RFC 9457. Для своего `@ControllerAdvice` документация предлагает расширить `ResponseEntityExceptionHandler`, если нужно перехватить эти исключения и сохранить единый формат ответа. См. [problem-details.md](problem-details.md).

## Источники

- Servlet Web Applications, Spring Boot 4.2.1: https://docs.spring.io/spring-boot/4.2.1/reference/web/servlet.html
- Error Responses, Spring Framework: https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-rest-exceptions.html
