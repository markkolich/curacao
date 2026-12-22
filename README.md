# Curacao

A lightweight, open source toolkit for building REST/HTTP-based integration layers on top of asynchronous servlets.

<img src="docs/bluedrink.jpg">

Many years ago, while exploring asynchronous servlets and HTTP-based integration layers, I went searching for a
very simple, very lightweight toolkit to help me build web-services quickly. Something simple for personal,
non-commercial projects so I could get up and running quickly. I didn't find anything I was particularly comfortable
with, so I built Curacao because I wanted to learn more about the internals of many of these frameworks.

To that end, Curacao is deliberately small:

- The core library is a single JAR under 200 KB.
- An application is configured with a few annotations and one HOCON file, with no code generation.
- Its core depends only on a few well-known libraries: Guava, Typesafe Config, ClassGraph, SLF4J and Apache Commons.
- It runs in any Jakarta Servlet 5+ container, or embedded from your own `main()` method.

Curacao maps HTTP requests to plain Java methods with a few annotations, injects their arguments from the
request, and renders whatever they return. Every request is handled asynchronously on Curacao's own thread
pool, so a slow controller never holds up the servlet container's threads.

A request flows through Curacao like this:

1. The dispatcher servlet receives the request and hands it to Curacao's thread pool.
2. The **route table** finds the controller method whose `@Route` matches the request's method and path.
3. The route's **request filters** run. Any of them can reject the request by throwing an exception.
4. **Argument mappers** resolve each of the method's parameters from the request.
5. The **controller method** is invoked.
6. A **response mapper** for the type of what it returned, or of the exception it threw, writes the response.

Everything is discovered at startup by scanning one package of your application, the **boot package**.
Controllers, components and mappers are created once and wired together through their constructors.

## Contents

- [Latest version](#latest-version)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [Controllers](#controllers)
- [Routes](#routes)
- [Components and dependency injection](#components-and-dependency-injection)
- [Request filters](#request-filters)
- [Argument mappers](#argument-mappers)
- [Response mappers](#response-mappers)
- [Other modules](#other-modules)
- [Compiling](#compiling)
- [Running the examples](#running-the-examples)
- [License](#license)

## Latest version

See the [Releases page](https://github.com/markkolich/curacao/releases) to find the latest version.

Releases are published to my Maven repository at `https://markkolich.github.io/repo`:

```xml
<repositories>
    <repository>
        <id>markkolich.github.io</id>
        <url>https://markkolich.github.io/repo</url>
    </repository>
</repositories>
```

## Getting started

Curacao requires Java 11 or later (or, Java 17 for `curacao-jetty12-server`).

### 1. Add the dependencies

The core library, and its Jakarta Servlet module:

```xml
<dependency>
    <groupId>curacao</groupId>
    <artifactId>curacao</artifactId>
    <version>${curacao.version}</version>
</dependency>
<dependency>
    <groupId>curacao</groupId>
    <artifactId>curacao-servlet-jakarta</artifactId>
    <version>${curacao.version}</version>
</dependency>
```

`curacao-servlet-jakarta` runs on Jakarta Servlet 5 or later (Jetty 11+, Tomcat 10+). Add `curacao-gson` or
`curacao-jackson` for JSON.

### 2. Name your boot package

Create `src/main/resources/application.conf`, naming the package Curacao scans for your classes:

```hocon
curacao {
  boot-package = "com.example.myapp"
}
```

Only that package and its subpackages are scanned. See
[curacao-examples' application.conf](curacao-examples/src/main/resources/application.conf).

### 3. Write a controller

```java
package com.example.myapp.controllers;

@Controller
public final class HelloController {

    @Route("^/hello/(?<name>[a-z]+)$")
    public String hello(
            @Path("name") final String name) {
        return "Hello, " + name + "!";
    }

}
```

A `String` is rendered as `text/plain`, so `GET /hello/world` answers `Hello, world!`.

### 4. Run it

**In a servlet container.** Register Curacao's context listener and dispatcher servlet in `web.xml`, with async
support on:

```xml
<listener>
    <listener-class>curacao.servlet.jakarta.CuracaoJakartaContextListener</listener-class>
</listener>

<servlet>
    <servlet-name>Curacao</servlet-name>
    <servlet-class>curacao.servlet.jakarta.CuracaoJakartaDispatcherServlet</servlet-class>
    <load-on-startup>1</load-on-startup>
    <async-supported>true</async-supported>
</servlet>
<servlet-mapping>
    <servlet-name>Curacao</servlet-name>
    <url-pattern>/*</url-pattern>
</servlet-mapping>
```

The examples' [web.xml](curacao-examples/src/main/webapp/WEB-INF/web.xml) maps a
[subclass of the dispatcher servlet](curacao-examples/src/main/java/curacao/examples/ExampleCustomDispatcherServlet.java)
at `/api/*`, which hooks into startup and times every response.

**As an embedded server.** `curacao-jetty12-server` builds an embedded Jetty 12 server around your app, so a
`main()` is all you need:

```java
public static void main(
        final String... args) throws Exception {
    final Server server = new CuracaoJettyServer.Builder("/")
            .setPort(8080)
            .build();
    server.start();
    server.join();
}
```

See [curacao-embedded's ServerBootstrap](curacao-embedded/src/main/java/curacao/embedded/ServerBootstrap.java)
for a fuller example (static files, gzip, a servlet filter), and the
[curacao-jetty12-server README](curacao-jetty12-server/README.md) for every option.

## Configuration

Curacao reads its configuration with [Typesafe Config](https://github.com/lightbend/config). Your
`application.conf` overrides the defaults in Curacao's
[reference.conf](curacao/src/main/resources/reference.conf):

```hocon
curacao {
  # The package scanned for controllers, components and mappers. Required.
  boot-package = "com.example.myapp"

  # How long a request may take before the container times it out. 0 means no timeout.
  async-context-timeout = 30s

  # The threads that handle requests, at least 1.
  thread-pool.handler-size = 256
  # How many requests may wait for a thread when all are busy. Past that, a request gets a 503.
  thread-pool.queue-size = 1024
  thread-pool.name-format = "myapp-%d"

  # The largest request body a @RequestBody parameter buffers.
  mappers.request.max-request-body-size = 16k
}
```

## Controllers

A controller is a class annotated with `@Controller` whose `@Route` methods handle requests. Curacao creates one
instance of each controller at startup and shares it across every request, so a controller should hold no
per-request state.

Its constructor can ask for components, as described in
[Components and dependency injection](#components-and-dependency-injection).
[LoginController](curacao-examples/src/main/java/curacao/examples/controllers/LoginController.java) gets a
session cache and an authenticator this way:

```java
@Controller
public final class LoginController {

    private final SessionCache cache_;
    private final UserAuthenticator authenticator_;

    @Injectable
    public LoginController(
            final SessionCache cache,
            final UserAuthenticator authenticator) {
        cache_ = cache;
        authenticator_ = authenticator;
    }

    // ... @Route methods

}
```

### Controller base classes

An abstract class can hold routes for its subclasses. Curacao never instantiates an abstract controller: its
routes are served by each concrete subclass.
[AbstractParentExampleController](curacao-examples/src/main/java/curacao/examples/controllers/AbstractParentExampleController.java)
declares a route that
[AbstractChildExampleController](curacao-examples/src/main/java/curacao/examples/controllers/AbstractChildExampleController.java)
serves.

A base class can also carry [request filters](#request-filters) for every subclass with
`@Controller(filters = ...)`. Every subclass of a `@Controller` is a controller too, annotated or not.
`@Controller` can't be put on an interface.

### Asynchronous and streamed responses

A controller method that returns `void` (or `null`) is in charge of the whole response. Curacao renders nothing
for it and leaves the request open: the method sets the status and headers, writes the body, and then calls
`complete()` on the request's `AsyncContext`, which it takes as an argument along with the `HttpResponse`. Routing,
filters and argument mappers have already run by then; only the response is left to the method.

```java
@Route("^/api/export\\.csv$")
public void export(
        final AsyncContext context,
        final HttpResponse response) {
    try {
        response.setStatus(SC_OK);
        response.setContentType(CSV_UTF_8.toString());
        response.setHeader(CONTENT_DISPOSITION, "attachment; filename=\"export.csv\"");
        try (Writer w = response.getWriter()) {
            for (final Row row : rows_.all()) {
                w.write(row.toCsvLine());
                w.write('\n');
            }
        }
    } catch (final Exception e) {
        LOG.warn("Failed to write the export.", e);
    } finally {
        context.complete(); // Required: Curacao won't complete the request for you.
    }
}
```

Call `complete()` in a `finally` block, so a failure still finishes the request, and don't let an exception
escape the method after that: Curacao would try to render it on a request that's already complete. If the method
never calls `complete()`, the request stays open until the `async-context-timeout` (30 seconds by default)
expires. The examples:

- [JspExampleController](curacao-examples/src/main/java/curacao/examples/controllers/JspExampleController.java)
  dispatches the request to a JSP with `context.dispatch(...)`.
- [StreamedChunkedResponseController](curacao-examples/src/main/java/curacao/examples/controllers/StreamedChunkedResponseController.java)
  writes a chunked response, flushing as it goes, then calls `context.complete()`.
- [AsyncTimeoutController](curacao-examples/src/main/java/curacao/examples/controllers/AsyncTimeoutController.java)
  takes longer than the examples' `async-context-timeout`, to show how a timeout is handled.

When a request times out, Curacao sends the timeout's response and completes the request, but the controller method
keeps running. If the response was already being rendered, Curacao can't send its own: if none of it was sent yet, the
container answers with its error page, and otherwise Curacao cuts the connection, so the client can tell the response is
incomplete. Either way, from then on, the request's `HttpRequest`, `HttpResponse` and `AsyncContext`, and the streams
and writers they gave out, throw an `AsyncException.WithCompletedRequest` on every call: the container reuses its
request and response objects for the next request on the same connection, which may be another user's. So a slow method
can't read the next request or write into its response, and neither can any other thread still holding them. The objects
`getDelegate()` returns are the container's own, and aren't protected this way: don't keep them, or use them, past the
method's own work. A long-running method can check `CuracaoContext.isCompleted()` to stop once its request has timed
out, and a request that waited for a thread past its timeout isn't run at all.

## Routes

`@Route` maps a controller method to a path pattern and one or more HTTP methods:

```java
@Route("^/api/users$")                                   // HEAD and GET, the default
@Route(value = "^/api/users$", methods = Method.POST)     // POST only
@Route(value = "^/api/mcp$", methods = {GET, DELETE})     // several methods
```

The methods are TRACE, OPTIONS, HEAD, GET, POST, PUT, PATCH and DELETE. A request whose path a route matches, but
not for its method, gets a 405 with an `Allow` header naming the methods that are routed. A method outside that list
gets a 501.

The pattern is matched against the request's path within the application: its URI without the context path.
The examples are deployed at `/curacao` with the dispatcher at `/api/*`, so a request for
`/curacao/api/json/gson` matches `^/api/json/gson$`.

### Path patterns

By default a pattern is a Java regular expression. Named capturing groups become path variables, which a method
reads with `@Path`. From
[QueryParameterExampleController](curacao-examples/src/main/java/curacao/examples/controllers/QueryParameterExampleController.java):

```java
@Route("^/api/pathparameters/(?<string>[A-Za-z0-9]+)/(?<int>[0-9]+)$")
public String pathParameters(
        @Path("string") final String string,
        @Path("int") final Integer integerNumber) {
    // ...
}
```

To use Ant-style patterns instead, name the matcher, `curacao.matchers.ant.CuracaoAntPathMatcher`. `{name}` is
a variable, `*` matches within a path segment and `**` across segments:

```java
@Route(value = "/users/{id}", matcher = CuracaoAntPathMatcher.class)
```

[EmbeddedSampleController](curacao-embedded/src/main/java/curacao/embedded/controllers/EmbeddedSampleController.java)
uses Ant patterns. You can also write your own matcher by implementing
[CuracaoPathMatcher](curacao/src/main/java/curacao/matchers/CuracaoPathMatcher.java).

Both matchers cap how much work one match can do: a regex runs over a `MaxAttemptsCharSequence`, which gives up after
a million character reads. A path crafted to make a pattern backtrack then fails the request with a 500 in a few
milliseconds, instead of taking a thread for minutes. A custom matcher that runs a regex can wrap the path the same
way, with `new MaxAttemptsCharSequence(path)` from `curacao.matchers`.

### When several routes match

If more than one route matches a request, the most specific one handles it: the one with the fewest variables
and wildcards, then the most literal characters. So `^/users/me$` wins over `^/users/(?<id>[^/]+)$` for
`/users/me`. Two matching routes that are equally specific fail the request with a 500 that names both.

Startup fails if one HTTP method and pattern are mapped to two methods, or if a regular expression doesn't
compile.

## Components and dependency injection

A component is a singleton your controllers, filters and mappers depend on: a database client, a cache, a
configured JSON mapper. Annotate the class with `@Component`, and it's created once at startup and passed to
every constructor that asks for its type.

A class with dependencies marks one constructor `@Injectable`. A class without one needs a public no-argument
constructor. From
[UserAuthenticator](curacao-examples/src/main/java/curacao/examples/components/UserAuthenticator.java):

```java
@Component
public final class UserAuthenticator {

    private final UserAuthenticatorConfig config_;

    @Injectable
    public UserAuthenticator(
            final UserAuthenticatorConfig config) {
        config_ = config;
    }

}
```

How a constructor parameter is resolved:

- **By type.** A parameter gets the one component assignable to its type, whether that's the class, a
  superclass or an interface.
  [SessionCache](curacao-examples/src/main/java/curacao/examples/components/SessionCache.java) is an interface;
  asking for it gets
  [GuavaSessionCache](curacao-examples/src/main/java/curacao/examples/components/GuavaSessionCache.java).
- **Several matches.** If several components match, the one marked `@Component(primary = true)` wins. Otherwise
  startup fails and lists them.
- **Every match.** A `List<T>` parameter gets every component assignable to `T`, sorted by class name.
- **No match.** Startup fails. Nothing is ever injected as null.
- **The servlet context.** A component can also ask for the container's `ServletContext`, as
  [AsyncHttpClientComponent](curacao-examples/src/main/java/curacao/examples/components/AsyncHttpClientComponent.java)
  does.

Components are created in dependency order, and static nested classes can be components too, as
[GsonComponent](curacao-examples/src/main/java/curacao/examples/components/GsonComponent.java) shows.

### Replacing components

`@Component(replaces = X.class)` swaps one component for another: `X` is never created, and anything asking for
its type gets the replacement.
[UnitedStates](curacao-examples/src/main/java/curacao/examples/components/suppress/UnitedStates.java) replaces
[Croatia](curacao-examples/src/main/java/curacao/examples/components/suppress/Croatia.java), so
[CountryConsumer](curacao-examples/src/main/java/curacao/examples/components/suppress/CountryConsumer.java)
gets the United States when it asks for a
[Country](curacao-examples/src/main/java/curacao/examples/components/suppress/Country.java).

`@Component(suppress = "com.example.legacy.*")` does the same by class name, for classes that may not be on the
classpath.

### Lifecycle

A component that implements `ComponentInitializable` is initialized after it's created, and one that implements
`ComponentDestroyable` is destroyed when the application shuts down, in reverse order.
[AsyncHttpClientComponent](curacao-examples/src/main/java/curacao/examples/components/AsyncHttpClientComponent.java)
closes its HTTP client this way.

## Request filters

A request filter runs before a route's controller method. It can let the request through, attach something to
it for the controller, or reject it by throwing an exception, which is then rendered like any other (see
[Exceptions](#exceptions)).

Implement [CuracaoRequestFilter](curacao/src/main/java/curacao/filters/CuracaoRequestFilter.java).
[SessionAuthFilter](curacao-examples/src/main/java/curacao/examples/filters/SessionAuthFilter.java) rejects
requests without a valid session cookie:

```java
public final class SessionAuthFilter implements CuracaoRequestFilter {

    private final SessionCache cache_;

    @Injectable
    public SessionAuthFilter(
            final SessionCache cache) {
        cache_ = cache;
    }

    @Override
    public void filter(
            final CuracaoContext ctx) {
        // ... look up the session cookie
        if (session == null) {
            throw new InvalidOrMissingSessionException("No session found, user not authenticated.");
        }
    }

}
```

Filters aren't scanned: a route or controller names the ones it runs. Like controllers, they're created once and
can ask for components.

- **On a route:** `@Route(value = "^/api/home$", filters = SessionAuthFilter.class)`, as in
  [LoginController](curacao-examples/src/main/java/curacao/examples/controllers/LoginController.java).
- **On a controller:** `@Controller(filters = SessionAuthFilter.class)` runs it for every route of the
  controller and of its subclasses.

A route runs the filters of each `@Controller` up its class hierarchy, starting at the topmost superclass, then
its own route's filters. Each filter class runs once, where it's first listed. A subclass can add filters but
can't drop its superclasses', so a shared base class is a safe place for authentication:

```java
@Controller(filters = {AllowedHostFilter.class, ApiAuthenticationFilter.class})
public abstract class AbstractApiController {
}

@Controller
public final class UsersController extends AbstractApiController {

    @Route("^/api/users$") // runs AllowedHostFilter, then ApiAuthenticationFilter
    public UserList list() {
        // ...
    }

}
```

## Argument mappers

Each parameter of a controller method is resolved from the request by an argument mapper.

### Built-in argument types

| Parameter | What it gets |
|---|---|
| `@Path("name") String` | A path variable from the route's pattern |
| `@Query("name") String` | A query string parameter; `@Query(value = "name", required = true)` fails the request with a 400 when it's missing |
| `@Header("name") String` | A request header |
| `@Cookie("name") String` | A cookie's value |
| `@UserAgent`, `@ContentType`, `@Accept`, `@Authorization`, `@Host`, ... `String` | Common headers, by name |
| `@RequestUri String` | The request URI |
| `@RequestAttribute("name") Object` | A request attribute |
| `HttpRequest`, `HttpResponse` | The request and response |
| `AsyncContext` | The request's async context, to finish the response yourself |
| `CuracaoContext` | The request's context, with anything filters attached |
| `CuracaoInvokable` | The route being invoked: its controller class and method |
| `ServletContext`, `InputStream`, `OutputStream` | The container's context, and the request and response streams |

`@Path` and `@Query` values convert to `Integer`, `Long`, `Float`, `Double`, `Boolean` and `Character` too, as
[QueryParameterExampleController](curacao-examples/src/main/java/curacao/examples/controllers/QueryParameterExampleController.java)
shows. Nullness annotations are ignored when picking a mapper, so `@Nullable @Query("q") String q` works.

[CustomAnnotationExampleController](curacao-examples/src/main/java/curacao/examples/controllers/CustomAnnotationExampleController.java)
reads the annotations on its own class and method through its `CuracaoInvokable`.

### Request bodies

`@RequestBody` reads the request body, as whatever type the parameter is. From
[PostBodyExampleController](curacao-examples/src/main/java/curacao/examples/controllers/PostBodyExampleController.java):

```java
@Route(value = "^/api/postbody$", methods = Method.POST)
public String postBody(
        @RequestBody final Multimap<String, String> post, // a form body, parsed
        @RequestBody final String rawBody,                 // the whole body, decoded with its charset
        @RequestBody("data") final String data,            // one form field
        @RequestBody final byte[] body) {                  // the raw bytes
    // ...
}
```

A body larger than `max-request-body-size` (or the annotation's `maxSizeInBytes`) is refused with a 413, and a
`Content-Type` charset that isn't supported with a 415.

To read a body as your own type, such as JSON, write a mapper for it. Curacao's body mapper base classes handle
the buffering and size limit, and hand you the body as a reader, bytes, a `ByteBuffer` or a string.
[ExampleJacksonArgumentMapper](curacao-examples/src/main/java/curacao/examples/mappers/request/ExampleJacksonArgumentMapper.java)
parses a JSON body with Jackson:

```java
@Mapper
public final class ExampleJacksonArgumentMapper
        extends AbstractInputStreamReaderRequestBodyMapper<ExampleJacksonRequestEntity> {

    private final ObjectMapper mapper_;

    @Injectable
    public ExampleJacksonArgumentMapper(
            final JacksonComponent jackson) {
        mapper_ = jackson.getMapperInstance();
    }

    @Override
    public ExampleJacksonRequestEntity resolveWithReader(
            final InputStreamReader reader) throws Exception {
        return mapper_.readValue(reader, ExampleJacksonRequestEntity.class);
    }

}
```

[JacksonExampleController](curacao-examples/src/main/java/curacao/examples/controllers/JacksonExampleController.java)
then takes `@RequestBody final ExampleJacksonRequestEntity entity`. The Gson version is
[ExampleGsonArgumentMapper](curacao-examples/src/main/java/curacao/examples/mappers/request/ExampleGsonArgumentMapper.java),
used by [GsonExampleController](curacao-examples/src/main/java/curacao/examples/controllers/GsonExampleController.java).

### Writing an argument mapper

An argument mapper is a `@Mapper` class extending
[AbstractControllerArgumentMapper](curacao/src/main/java/curacao/mappers/request/AbstractControllerArgumentMapper.java)`<T>`
for the parameter type it resolves. `resolve` gets the parameter's annotation, if any, and the request's
context; it returns the value, or null if it can't.
[ReverseUserAgentArgumentMapper](curacao-examples/src/main/java/curacao/examples/mappers/request/ReverseUserAgentArgumentMapper.java)
resolves every `ReverseUserAgent` parameter:

```java
@Mapper
public final class ReverseUserAgentArgumentMapper
        extends AbstractControllerArgumentMapper<ReverseUserAgent> {

    @Override
    public ReverseUserAgent resolve(
            final Annotation annotation,
            final CuracaoContext ctx) {
        final String ua = ctx.getRequest().getHeader(USER_AGENT);
        return (ua != null) ? new ReverseUserAgent(new StringBuilder(ua).reverse().toString()) : null;
    }

}
```

[ReverseUserAgentControllerArgumentExample](curacao-examples/src/main/java/curacao/examples/controllers/ReverseUserAgentControllerArgumentExample.java)
just takes a `final ReverseUserAgent reverse` parameter.

Mappers are keyed by the parameter's exact type, and can ask for components through an `@Injectable`
constructor. If several mappers handle one type, yours are asked first, in class name order, then Curacao's
built-in ones. The first to return non-null wins.

### Mappers for an annotation

To resolve only parameters that carry an annotation of your own, extend
[AbstractAnnotatedArgumentMapper](curacao/src/main/java/curacao/mappers/request/AbstractAnnotatedArgumentMapper.java)`<A, T>`.
It's asked only for `T` parameters annotated with `@A`, and only it is asked for them. For example, the signed-in
user that an authentication filter attached to the request:

```java
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.PARAMETER)
public @interface Admin {
}

@Mapper
public final class AdminArgumentMapper extends AbstractAnnotatedArgumentMapper<Admin, User> {

    @Override
    public User resolveWithAnnotation(
            final Admin annotation,
            final CuracaoContext context) {
        return context.getProperty(ADMIN_PROPERTY);
    }

}

@Route("^/admin/users$")
public UserList users(
        @Admin final User admin) {
    // ...
}
```

The annotation must be kept at runtime, or startup fails.

## Response mappers

Whatever a controller method returns, or throws, is rendered by the response mapper for its type. Your own
mappers come first: of those whose type matches, the most specific wins. Curacao's built-in mappers are used
only when none of yours match.

### Built-in responses

| Returned | Rendered as |
|---|---|
| A `CuracaoEntity` | Its status, headers, content type and body |
| A `ResponseEntity` | Without a body, its status and headers; with one, a 500 unless a mapper of yours writes it (see [JSON](#json)) |
| A `CuracaoException.WithStatus`, thrown | Its status and headers, with no body |
| Any other exception, thrown | A 500 with no body |
| Anything else | Its `toString()` as `text/plain; charset=utf-8` |
| `void` | Nothing: the method finishes the response itself through its `AsyncContext` |

### Entities

A [CuracaoEntity](curacao/src/main/java/curacao/entities/CuracaoEntity.java) is a response that writes itself.
Only `write(OutputStream)` is required. `getStatus()` defaults to 200, `getHeaders()` to none, and
`getContentType()` to the `Content-Type` among the headers, if there is one:

```java
public final class CachedTextEntity implements CuracaoEntity {

    @Nonnull
    @Override
    public Multimap<String, String> getHeaders() {
        return ImmutableListMultimap.of(HttpHeaders.CACHE_CONTROL, "max-age=60");
    }

    @Nonnull
    @Override
    public String getContentType() {
        return MediaType.PLAIN_TEXT_UTF_8.toString();
    }

    @Override
    public void write(
            final OutputStream os) throws Exception {
        os.write("Hello!".getBytes(StandardCharsets.UTF_8));
    }

}
```

Each header replaces any header of the same name already on the response, such as one a filter set.

Curacao comes with entities for common responses: `TextPlainUtf8CuracaoEntity`, `OctetStreamCuracaoEntity`,
`PdfCuracaoEntity`, `PngCuracaoEntity`, `JpegCuracaoEntity`, `GifCuracaoEntity`, and, with no body,
`StatusCodeOnlyCuracaoEntity` and `StatusCodeAndHeadersCuracaoEntity`.
[BasicAuthExampleController](curacao-examples/src/main/java/curacao/examples/controllers/BasicAuthExampleController.java)
returns text entities with different statuses.

### Responses without a body

There are two ways to send a status, and any headers, with no body. The client gets the same response either way, so
use whichever suits the method:

```java
// With an entity:
return new StatusCodeOnlyCuracaoEntity(SC_NO_CONTENT);
return new StatusCodeAndHeadersCuracaoEntity(SC_FOUND, ImmutableListMultimap.of(LOCATION, "/login"));

// With a ResponseEntity:
return ResponseEntity.status(SC_NO_CONTENT).build();
return ResponseEntity.status(SC_FOUND).header(LOCATION, "/login").build();
```

A method that sometimes has a body and sometimes doesn't can declare `ResponseEntity<T>` and return either (see
[JSON](#json)).

### Cookies

[CookieBaker](curacao/src/main/java/curacao/util/http/CookieBaker.java) builds a cookie and adds it to a response.
Cookies are `HttpOnly` unless you say otherwise. `JakartaHttpCookie.Extensions.newCookieBuilder()` starts one:

```java
JakartaHttpCookie.Extensions.newCookieBuilder()
        .setName("session")
        .setValue(sessionId)
        .setSecure(true)
        .build()
        .bake(response);
```

A domain or path that holds a `;`, a `,` or a control character is refused when the baker is built, since it would end
the attribute and let the rest add attributes of its own. For anything the builder doesn't set, such as a `SameSite`
attribute, give the builder your own factory, which creates the container's cookie and can set whatever it supports.
`SameSite=Lax` or `Strict` on a session cookie keeps other sites' forms and scripts from sending it (cross-site request
forgery):

```java
new CookieBaker.Builder((name, value) -> {
    final Cookie cookie = new Cookie(name, value); // jakarta.servlet.http.Cookie
    cookie.setAttribute("SameSite", "Lax"); // Servlet 6, such as Jetty 12
    return new JakartaHttpCookie(cookie);
})
        .setName("session")
        .setValue(sessionId)
        .setSecure(true)
        .build()
        .bake(response);
```

Cookie attributes are new in Servlet 6, so `setAttribute` isn't there on Jetty 11 or with `curacao-servlet-javax`. A
cookie read from a request, or any `HttpCookie`, gives the container's own cookie through `getDelegate()`.

### JSON

The response types are plain data, and a response mapper serializes them through the one object mapper the app
configures. Three pieces:

**Plain data.** A record, a POJO or an interface with `@JsonProperty` getters. It extends no Curacao type, and
any property name is fine, `status` and `body` included:

```java
public record UserResponse(
        @JsonProperty("id") String id,
        @JsonProperty("name") String name) {

}
```

**A `ResponseEntity` for the status and headers.** A controller returns the data in a core
[ResponseEntity](curacao/src/main/java/curacao/entities/ResponseEntity.java)`<T>` when it needs more than a 200:

```java
return ResponseEntity.ok(user);
return ResponseEntity.status(SC_CREATED).header(LOCATION, "/users/" + user.id()).body(user);
return ResponseEntity.status(SC_NO_CONTENT).build();
```

The body is never null: `ok(null)` and `body(null)` throw, and `build()` makes a response without one. Never return
`null` from a method declared to return a `ResponseEntity`: Curacao renders nothing for a null, and the request hangs
until it times out (see [Asynchronous and streamed responses](#asynchronous-and-streamed-responses)).

**A response mapper that writes it.** Configure the `ObjectMapper` once, in a component, and give it to a response
mapper for `ResponseEntity`. `curacao-jackson`'s
[AbstractJacksonReturnTypeMapper](curacao-jackson/src/main/java/curacao/jackson/mappers/AbstractJacksonReturnTypeMapper.java)`<T>`
is that mapper, already written: a subclass only passes the `ObjectMapper` to its constructor. (Curacao finds only
your own mappers, in your boot package, so it can't ship a concrete one.) It renders a
[JacksonEntity](curacao-jackson/src/main/java/curacao/jackson/entities/JacksonEntity.java), which sends a
`ResponseEntity`'s status and headers, and streams its body as UTF-8 JSON, never holding it in memory. A
`ResponseEntity` without a body has no JSON to write, so the mapper sends just its status and headers.

A mapper that builds a `JacksonEntity` itself calls `JacksonEntity.of(mapper, responseEntity)` for a `ResponseEntity`
with a body (one without a body is refused), or `JacksonEntity.of(mapper, value)` for any other value, sent as a 200.
A `ResponseEntity` held as an `Object` is still sent as its status, headers and body, never written as the wrapper
itself.

```java
@Component
public final class JsonComponent {

    private final ObjectMapper mapper_;

    public JsonComponent() {
        mapper_ = new ObjectMapper(); // Configured once, here.
    }

    public ObjectMapper getObjectMapper() {
        return mapper_;
    }

}

@Mapper
public final class ResponseEntityMapper extends AbstractJacksonReturnTypeMapper<ResponseEntity<?>> {

    @Injectable
    public ResponseEntityMapper(
            final JsonComponent json) {
        super(json.getObjectMapper());
    }

}
```

One mapper for `ResponseEntity<?>` writes every `ResponseEntity`, whatever its body's type: the mapper is chosen by
the class a controller returns, so you can't have a different one per body type.

A `ResponseEntity` without a body is sent with no Content-Type. One with a body is sent as `application/json;
charset=utf-8`, unless it sets its own Content-Type header, such as `application/problem+json`. That header changes
only the label: the body is still written as JSON, by Jackson.

[JacksonExampleController](curacao-examples/src/main/java/curacao/examples/controllers/JacksonExampleController.java)
returns a `ResponseEntity` of
[ExampleJacksonResponse](curacao-examples/src/main/java/curacao/examples/entities/ExampleJacksonResponse.java),
which
[JacksonResponseEntityMapper](curacao-examples/src/main/java/curacao/examples/mappers/response/JacksonResponseEntityMapper.java)
writes.

To return data without wrapping it, have your response types implement a marker interface of your own, and add a
mapper for it the same way, `extends AbstractJacksonReturnTypeMapper<ApiResponse>`: it sends any value other than a
`ResponseEntity` as a 200. A mapper for an interface renders every type that implements it.

Data returned unwrapped is always a 200, so a forgotten `ResponseEntity` sends a 200 where you meant, say, a 201,
and nothing catches it. Where the status is part of a route's contract (creating a link is always a 201), declare
the method to return `ResponseEntity<T>` rather than `T`: then returning the data without its status doesn't
compile.

An exception that carries a status, a `CuracaoException.WithStatus`, is rendered by a mapper for it that extends
[AbstractJacksonExceptionMapper](curacao-jackson/src/main/java/curacao/jackson/mappers/AbstractJacksonExceptionMapper.java)`<T>`.
You give it the error to send as the body, and it sends that with the exception's own status and headers (see
[Exceptions](#exceptions)):

```java
@Mapper
public final class ApiExceptionMapper extends AbstractJacksonExceptionMapper<ApiException> {

    @Injectable
    public ApiExceptionMapper(
            final JsonComponent json) {
        super(json.getObjectMapper());
    }

    @Nonnull
    @Override
    protected Object toError(
            @Nonnull final ApiException exception) {
        return ImmutableMap.of("error", Strings.nullToEmpty(exception.getMessage()));
    }

}
```

If `toError` throws or returns null, Curacao logs an error and sends the exception's status and headers without a body.

For any other exception, such as a catch-all for `Exception`, extend `AbstractJacksonReturnTypeMapper` and override
`render`, choosing the status yourself: `renderJson(response, ResponseEntity.status(status).body(error))`. There, don't
let building the error throw: an exception thrown from a mapper isn't rendered by another mapper, so the client gets an
empty 500 rather than your error. Guard against a null message, as above, and anything else that could fail.

If a value can't be serialized, Curacao logs the exception. If none of the response was sent yet, the client gets an
empty 500; if part of it was, its status and headers were already sent, so Curacao cuts the connection, and the client
can tell the response is incomplete.

If no mapper of yours renders a `ResponseEntity`, Curacao sends one without a body as its status and headers, and
one with a body as a 500, logging an error, since it can't know how to write the body. So that it doesn't come as a
surprise, startup logs a warning naming every route that returns a `ResponseEntity` when no mapper of yours renders
one.

`curacao-gson` has the same thing for Gson:
[AbstractGsonReturnTypeMapper](curacao-gson/src/main/java/curacao/gson/mappers/AbstractGsonReturnTypeMapper.java)`<T>`,
which renders a [GsonEntity](curacao-gson/src/main/java/curacao/gson/entities/GsonEntity.java), and
[AbstractGsonExceptionMapper](curacao-gson/src/main/java/curacao/gson/mappers/AbstractGsonExceptionMapper.java)`<T>`
for exceptions. Gson writes fields, not getters, and writes an anonymous class as `null`, so its bodies are named
classes, records or maps, as in
[ExampleGsonResponseMapper](curacao-examples/src/main/java/curacao/examples/mappers/response/ExampleGsonResponseMapper.java).

In 9.0.0, these replaced `AbstractJacksonAppendableCuracaoEntity` and `AbstractGsonAppendableCuracaoEntity`, which
were response types and serializers in one.

### Exceptions

An exception thrown by a controller method or a filter is rendered by the response mapper for its type, just
like a return value. Curacao's own exceptions carry their status:

- `PathNotFoundException` (404) when no route matches, `MethodNotSupportedException` (405) when a route matches the
  path but not the method, and `MethodNotImplementedException` (501) for a method Curacao doesn't know
- `ResourceNotFoundException` (404) and `ResourceForbiddenException` (403)
- `MissingRequiredParameterException` and `ParameterValidationException` (400)
- `RequestTooLargeException` (413) and `UnsupportedMediaTypeException` (415)
- `ServiceUnavailableException` (503) when a request arrives while the application is shutting down, or while too
  many requests are waiting for a thread

Curacao logs a WARN for each failure it renders, with the exception's message. Line breaks and other control
characters in that message are escaped, since it can quote the request, so a request can't forge log lines. An
exception logged with its stack trace, at DEBUG or by your own code, still prints its message as it is. To escape those
too, do it in your log encoder: with Logback, `%replace(%msg%ex){'[\r\n]+', '\\n'}`, or a JSON encoder.

For your own errors, extend `CuracaoException.WithStatus`, which carries a status and, optionally, headers:
`new WithStatus(SC_CONFLICT, message)`, or `new WithStatus(SC_UNAUTHORIZED, headers, message)` for a 401 with its
`WWW-Authenticate` challenge. Either can take a cause as well. It carries no body. Curacao sends it as its status and
headers, and a mapper of yours can add a body: `getStatus()` and `getHeaders()` give them, and `toResponseEntity()`
starts a `ResponseEntity` with both, so `exception.toResponseEntity().body(error)` sends an error body with the
exception's status and headers. For a JSON error, `AbstractJacksonExceptionMapper` does that for you (see
[JSON](#json)). For example,
[InvalidOrMissingSessionException](curacao-examples/src/main/java/curacao/examples/exceptions/InvalidOrMissingSessionException.java)
is a 401.

To render an exception your own way, write a response mapper for it:

- [PathNotFoundExceptionMapper](curacao-examples/src/main/java/curacao/examples/mappers/response/PathNotFoundExceptionMapper.java)
  sends a text 404.
- [ResourceForbiddenExceptionMapper](curacao-examples/src/main/java/curacao/examples/mappers/response/ResourceForbiddenExceptionMapper.java)
  renders the 403 that
  [SampleEpochModTwoFilter](curacao-examples/src/main/java/curacao/examples/filters/SampleEpochModTwoFilter.java)
  throws.
- [InvalidOrMissingSessionExceptionMapper](curacao-examples/src/main/java/curacao/examples/mappers/response/InvalidOrMissingSessionExceptionMapper.java)
  redirects to the login page.
- [AsyncExceptionWithTimeoutExceptionMapper](curacao-examples/src/main/java/curacao/examples/mappers/response/AsyncExceptionWithTimeoutExceptionMapper.java)
  renders a request that timed out.

Since the most specific of your mappers wins, a mapper for `Exception` catches everything you haven't mapped
more specifically, and leaves your other mappers alone. It also catches Curacao's own exceptions, such as
`PathNotFoundException`, because your mappers are asked before the built-in ones. So it should send a
`CuracaoException.WithStatus`'s own status, `exception.getStatus()`, or an unknown path becomes a 500
rather than a 404. And it shouldn't send an unexpected exception's message or stack trace to the client.

### Writing a response mapper

A response mapper is a `@Mapper` class extending
[AbstractControllerReturnTypeMapper](curacao/src/main/java/curacao/mappers/response/AbstractControllerReturnTypeMapper.java)`<T>`.
It's used for every return value or exception assignable to `T`.
[MyCustomObjectReturnMapper](curacao-examples/src/main/java/curacao/examples/mappers/response/MyCustomObjectReturnMapper.java)
renders the `MyCustomObject` that
[CustomObjectExampleController](curacao-examples/src/main/java/curacao/examples/controllers/CustomObjectExampleController.java)
returns:

```java
@Mapper
public final class MyCustomObjectReturnMapper
        extends AbstractControllerReturnTypeMapper<MyCustomObject> {

    @Override
    public void render(
            final AsyncContext context,
            final HttpResponse response,
            final MyCustomObject entity) throws Exception {
        response.setStatus(SC_OK);
        response.setContentType(PLAIN_TEXT_UTF_8.toString());
        try (Writer w = response.getWriter()) {
            w.write(new StringBuilder(entity.toString()).reverse().toString());
        }
    }

}
```

Inside `render`, `renderEntity(response, entity)` writes any `CuracaoEntity`, so a mapper can build an entity and
hand it off, as the exception mappers above and the [JSON](#json) mappers do. Two mappers of yours for the
same type fail startup.

An exception thrown from `render` isn't rendered by another mapper: Curacao logs it. If none of the response was sent
yet, the client gets an empty 500, without the headers the mapper had set; if part of it was, Curacao cuts the
connection, so the client can tell the response is incomplete. So don't let building the response throw. (Jetty can cut
a connection; on a container that can't, the response ends where it stopped.)

A mapper for an interface renders every type that implements it, so one mapper can render a whole family of
response types, such as every record that implements an app's marker interface.

## Other modules

- **curacao-gson** and **curacao-jackson:** base classes for response mappers that write plain data and errors as JSON.
  See [JSON](#json).
- **curacao-freemarker:** renders [FreeMarker](https://freemarker.apache.org) templates, with optional HTML
  minification. Your app builds the FreeMarker `Configuration`, so the safe settings are yours to make:
  - Escape HTML. Name HTML templates `.ftlh`, which FreeMarker escapes when `setRecognizeStandardFileExtensions(true)`
    is set (the default from incompatible improvements 2.3.24 on), or call `setOutputFormat(HTMLOutputFormat.INSTANCE)`.
    Otherwise `${...}` writes request data into the page unescaped.
  - Call `setNewBuiltinClassResolver(TemplateClassResolver.SAFER_RESOLVER)`, or `ALLOWS_NOTHING_RESOLVER`, so a
    template can't create arbitrary Java objects with `?new`.
  - Leave `?api` off. It's off by default (`setAPIBuiltinEnabled(false)`).
- **curacao-mcp:** serves a [Model Context Protocol](https://modelcontextprotocol.io) server from a controller.
  See the [curacao-mcp README](curacao-mcp/README.md), and
  [McpExampleController](curacao-examples/src/main/java/curacao/examples/controllers/McpExampleController.java)
  with [ExampleMcpServer](curacao-examples/src/main/java/curacao/examples/components/mcp/ExampleMcpServer.java).
- **curacao-jetty12-server:** an embedded Jetty 12 server for your app (Java 17). See its
  [README](curacao-jetty12-server/README.md).
- **curacao-jetty11-server:** the same for Jetty 11, which is end of life. See its
  [README](curacao-jetty11-server/README.md).

## Compiling

Curacao runs on Java 11 or later, but building it takes Maven on Java 21 or later, which its Checkstyle version needs.

To compile & package the source:

```
mvn clean package
```

Resulting JARs and source JARs will be placed into the local `dist` directory.

## Running the examples

Working examples that demonstrate Curacao's flexibility can be found in the
[curacao-examples project](curacao-examples). Each guide above links to the example that shows it.

To compile and run the examples locally, on Jetty 12 (Maven itself must run on Java 21 or later):

```
mvn -am -pl curacao-examples package -Pjetty-run
```

Then hit <a href="http://localhost:8080/curacao">http://localhost:8080/curacao</a> in your favorite browser.

## License

Copyright (c) 2027 <a href="https://mark.koli.ch">Mark S. Kolich</a>

All code in this project is freely available for use and redistribution under the <a href="https://opensource.org/license/mit">MIT License</a>.

See <a href="https://github.com/markkolich/curacao/blob/master/LICENSE">LICENSE</a> for details.
