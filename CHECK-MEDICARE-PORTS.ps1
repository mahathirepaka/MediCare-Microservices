$ports = @(8761,8081,8082,8083,8084,8085,8086,8087,8088,8089,8080)
foreach ($port in $ports) {
    $r = Test-NetConnection localhost -Port $port -WarningAction SilentlyContinue
    "{0,-6} {1}" -f $port, ($(if ($r.TcpTestSucceeded) {"LISTENING"} else {"NOT LISTENING"}))
}
