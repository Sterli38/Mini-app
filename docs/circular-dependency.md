# Модуль 7 — циклическая зависимость бинов

## Какой был цикл

После разбиения `BankService` на сервисы получилось:

- `ClientService` → `AccountService` — чтобы отдать список счетов клиента (`getClientAccounts`);
- `AccountService` → `ClientService` — чтобы проверить клиента перед открытием счёта (`openAccount`).

```
ClientService ──► AccountService
      ▲                 │
      └─────────────────┘
```

## Этап 1: field injection — приложение стартует

```java
@Service
public class ClientService {
    @Autowired
    private AccountService accountService;
}

@Service
public class AccountService {
    @Autowired
    private ClientService clientService;
}
```

С `spring.main.allow-circular-references=true` (по умолчанию с Spring Boot 2.6 — `false`) цикл стартует:

1. Spring создаёт `ClientService` пустым конструктором и кладёт «раннюю» ссылку на недоделанный объект в кэш.
2. Для поля `accountService` создаёт `AccountService` пустым конструктором.
3. В `AccountService.clientService` кладёт раннюю ссылку из кэша — `AccountService` готов.
4. Готовый `AccountService` кладётся в `ClientService.accountService` — готов и `ClientService`.

Работает, потому что при field injection объект существует **раньше**, чем заполнены его поля.

## Этап 2: constructor injection — приложение не стартует

```java
@Service
public class ClientService {
    private final AccountService accountService;

    public ClientService(AccountService accountService) {
        this.accountService = accountService;
    }
}

@Service
public class AccountService {
    private final ClientService clientService;

    public AccountService(ClientService clientService) {
        this.clientService = clientService;
    }
}
```

Чтобы вызвать конструктор `ClientService`, нужен готовый `AccountService`; чтобы вызвать конструктор `AccountService`, нужен готовый `ClientService`. Объекта, на который можно отдать раннюю ссылку, ещё нет — его конструктор не вызван. Даже `allow-circular-references=true` не помогает:

```
BeanCurrentlyInCreationException: Error creating bean with name 'clientService':
Requested bean is currently in creation: Is there an unresolvable circular reference?

The dependencies of some of the beans in the application context form a cycle:
┌─────┐
|  clientService
↑     ↓
|  accountService
└─────┘
```

## Этапы 3–4: как разорвали цикл

Оба сервиса ходят в **репозитории** напрямую, а не друг в друга:

- `ClientService(ClientRepository, AccountRepository)` — счета клиента берёт через `accountRepository.findByClientId`;
- `AccountService(AccountRepository, ClientRepository)` — клиента проверяет через `clientRepository.findById`;
- `TransferService(AccountRepository, TransactionRepository)`.

```
ClientService ──► ClientRepository, AccountRepository
AccountService ─► AccountRepository, ClientRepository
```

Constructor injection везде (сервисы и контроллеры), поля `final`, `allow-circular-references` убран.
У каждого сервиса есть интерфейс (`ClientService`, `AccountService`, `TransferService`) и реализация с `@Service` (`ClientServiceImpl`, `AccountServiceImpl`, `TransferServiceImpl`); контроллеры зависят от интерфейсов.
На `TransferService.transfer()` добавлен `@Transactional`: списание, зачисление и записи в `transactions` — одна транзакция, при исключении всё откатывается; балансы сохраняет dirty checking.

## Почему цикл — плохой знак

- Сервисы знают друг о друге слишком много (сильная связанность), их трудно тестировать по отдельности.
- При field injection один из бинов какое-то время «недоделан» — обращение к нему в `@PostConstruct` может дать `NullPointerException`.
- Другие способы разрыва, если цикл всё же нужен: вынести общую логику в третий сервис, `@Lazy` на одном из параметров конструктора, события (`ApplicationEventPublisher`).
