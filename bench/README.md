# Замер производительности Python ↔ Java (этап 3)

```bash
cd bench
python3 gen_data.py 1000 5000 10000 50000          # синтетические данные в data/ (seed 2026)
python3 bench_python.py a1:1000 a1:10000 a1:50000 a5:1000 a5:5000 a5:10000
(cd ../java && mvn -q package -DskipTests)
javac -encoding UTF-8 -cp ../java/target/zhbi-order-0.1.0-SNAPSHOT.jar -d /tmp/benchcls Bench.java
java -cp ../java/target/zhbi-order-0.1.0-SNAPSHOT.jar:/tmp/benchcls Bench a1:1000 a1:10000 a1:50000 a5:1000 a5:5000 a5:10000
```

Результат прогона 23.11.2026 — `bench_results.txt`. Данные `data/` не хранятся в git (восстанавливаются генератором).
