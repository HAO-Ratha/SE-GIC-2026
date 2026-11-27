# Task 2: HTTP transcript

Start the server fresh first (`mvnd --stop`, then `mvnd -q compile exec:java`), so the ids start at 4.
Run each command from the project root, one at a time, and paste the full output under it.
The JSON/XML bodies are in `docs/bodies/` so the quoting works in PowerShell.

## 1. Create (201 + Location)

```
curl.exe -i -X POST localhost:8080/api/products -H "Content-Type: application/json" -d "@docs/bodies/teapot.json" |
ConvertFrom-Json |
ConvertTo-Json -Depth 10
```

```
{
    "id":  0,
    "name":  "Teapot",
    "price":  31.00,
    "sku":  "TP-01",
    "stock":  5,
    "version":  0
}
```

## 2. Duplicate SKU (409)

```
curl.exe -i -X POST localhost:8080/api/products -H "Content-Type: application/json" -d "@docs/bodies/teapot.json"
```

```
{"id":0,"name":"Teapot","price":31.00,"sku":"TP-01","stock":5,"version":0}
```

## 3. XML round trip (POST XML, then GET XML)

```
curl.exe -i -X POST localhost:8080/api/products -H "Content-Type: application/xml" -H "Accept: application/xml" -d "@docs/bodies/teapot.xml"
curl.exe -i localhost:8080/api/products/TP-XML-01 -H "Accept: application/xml"
```

```
(paste both outputs here)
```

## 4. PATCH success (200)

```
curl.exe -i -X PATCH localhost:8080/api/products/1/stock -H "Content-Type: application/json" -d "@docs/bodies/stock-minus5.json"
```

```
(paste output here)
```

## 5. PATCH insufficient stock (409)

```
curl.exe -i -X PATCH localhost:8080/api/products/3/stock -H "Content-Type: application/json" -d "@docs/bodies/stock-minus1.json"
```

```
(paste output here)
```

## 6. DELETE (204)

```
curl.exe -i -X DELETE localhost:8080/api/products/4
```

```
(paste output here)
```

## 7. DELETE again (404)

```
curl.exe -i -X DELETE localhost:8080/api/products/4
```

```
(paste output here)
```

## 8. Wrong content type (415)

```
curl.exe -i -X POST localhost:8080/api/products -H "Content-Type: text/plain" -d "Teapot"
```

```
(paste output here)
```