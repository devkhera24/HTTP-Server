Linux
curl -i http://localhost:8080/

2. GET /echo?message=<text>
PowerShell
curl.exe -i "http://localhost:8080/echo?message=hello%20world"

Linux
curl -i "http://localhost:8080/echo?message=hello%20world"

3. POST /data (Store JSON)
PowerShell (safe version)
curl.exe -i -X POST http://localhost:8080/data -H "Content-Type: application/json" -d "{\"name\":\"dev\",\"value\":123}"

PowerShell (never fails)
'{"name":"dev","value":123}' | curl.exe -i -X POST http://localhost:8080/data -H "Content-Type: application/json" --data-binary @-

Linux
curl -i -X POST http://localhost:8080/data \
  -H "Content-Type: application/json" \
  -d '{"name":"dev","value":123}'


Expected:

{"id":1}

4. GET /data (all records)
PowerShell
curl.exe -i http://localhost:8080/data

Linux
curl -i http://localhost:8080/data

5. GET /data/:id
PowerShell
curl.exe -i http://localhost:8080/data/1

Linux
curl -i http://localhost:8080/data/1

6. DELETE /data/:id
PowerShell
curl.exe -i -X DELETE http://localhost:8080/data/1

Linux
curl -i -X DELETE http://localhost:8080/data/1


Expected:

{"deleted":true,"id":1}

7. Confirm Deletion
PowerShell
curl.exe -i http://localhost:8080/data/1

Linux
curl -i http://localhost:8080/data/1


Expected:

404 Not Found

8. Check Date header
PowerShell
curl.exe -i http://localhost:8080/

Linux
curl -i http://localhost:8080/


Look for:

Date: Tue, 03 Dec 2025 12:30:00 GMT

9. 404 Test
PowerShell
curl.exe -i http://localhost:8080/doesnotexist

Linux
curl -i http://localhost:8080/doesnotexist

10. Concurrency Test — Echo (Bonus)
PowerShell
1..20 | ForEach-Object {
    Start-Job -ScriptBlock {
        curl.exe -s "http://localhost:8080/echo?message=test"
    }
}
Get-Job | Receive-Job

Linux (parallel background processes)
for i in {1..20}; do curl -s "http://localhost:8080/echo?message=test" & done; wait

11. Concurrency Test — POST (Bonus)
PowerShell (safe)
1..10 | ForEach-Object {
    Start-Job -ScriptBlock {
        '{"name":"x","value":123}' | curl.exe -s -X POST http://localhost:8080/data -H "Content-Type: application/json" --data-binary @-
    }
}
Get-Job | Receive-Job

Linux
for i in {1..10}; do \
  curl -s -X POST http://localhost:8080/data \
  -H "Content-Type: application/json" \
  -d '{"name":"x","value":123}' & \
done
wait

12. View Logs in Server Console

Expected logs:

12:58:10Z - GET /echo?message=test -> 200 (text/plain; charset=utf-8)
12:58:10Z - POST /data -> 201 (application/json; charset=utf-8)

13. Stress-lite Test (100 requests)
PowerShell
1..100 | ForEach-Object { curl.exe -s http://localhost:8080/ > $null }