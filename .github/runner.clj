(ns runner
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str])
  (:import (java.io RandomAccessFile)
           (java.util.concurrent TimeUnit)))

(def log-dir ".logs")

(def heartbeat-seconds 60)

(def default-timeout-minutes 9)

(defn- timeout-minutes []
  (or (some-> (System/getenv "TIMEOUT_MINUTES") str/trim not-empty parse-long)
      default-timeout-minutes))

(defn deadline []
  (+ (System/currentTimeMillis) (* 60 1000 (timeout-minutes))))

(defn- say [& parts]
  (println (apply str parts))
  (flush))

(defn format-duration [ms]
  (let [secs (quot ms 1000)]
    (format "%d:%02d" (quot secs 60) (mod secs 60))))

(defn- format-size [bytes]
  (cond
    (< bytes 1024) (str bytes " B")
    (< bytes (* 1024 1024)) (format "%d KB" (quot bytes 1024))
    :else (format "%.1f MB" (/ bytes 1024.0 1024.0))))

(defn- read-tail [file max-bytes]
  (if-not (fs/exists? file)
    ""
    (with-open [raf (RandomAccessFile. (str file) "r")]
      (let [len (.length raf)
            start (max 0 (- len max-bytes))
            buf (byte-array (- len start))]
        (.seek raf start)
        (.readFully raf buf)
        (String. buf)))))

(defn- tail-lines [file n]
  (->> (str/split-lines (read-tail file 65536))
       (take-last n)))

(defn- current-task [file]
  (->> (str/split-lines (read-tail file 65536))
       (keep #(second (re-find #"^> Task (\S+)" %)))
       last))

(defn- kill-tree [proc]
  (let [handle (.toHandle proc)
        descendants (doall (iterator-seq (.iterator (.descendants handle))))]
    (doseq [h (reverse descendants)]
      (.destroyForcibly h))
    (.destroyForcibly handle)
    (.waitFor proc 10 TimeUnit/SECONDS)))

(def ^:private gradle-summary-patterns
  [#"^e: "
   #" FAILED$"
   #"\.kts?:\d+:\d+"
   #"^\s+\S+(Exception|Error)\w*\b"
   #"^\s+at .*Test"])

(defn- what-went-wrong [lines]
  (->> lines
       (drop-while #(not (str/starts-with? % "* What went wrong")))
       (take-while #(not (str/starts-with? % "* Try")))))

(defn- gradle-summary [file]
  (let [lines (str/split-lines (read-tail file (* 4 1024 1024)))
        matches (filter (fn [line] (some #(re-find % line) gradle-summary-patterns)) lines)
        summary (distinct (concat (take 60 matches) (what-went-wrong lines)))]
    (if (seq summary) summary (take-last 40 lines))))

(defn- failure-output [{:keys [summary]} file]
  (if (= summary :gradle)
    (gradle-summary file)
    (tail-lines file 60)))

(defn- prefix [index total]
  (if total (format "[%d/%d] " index total) ""))

(defn- heartbeat [step file started]
  (let [task (current-task file)]
    (say "      still running " (:name step)
         " (" (format-duration (- (System/currentTimeMillis) started))
         ", log " (format-size (if (fs/exists? file) (fs/size file) 0))
         (when task (str ", at " task))
         ")")))

(defn- wait-for [proc step file started deadline]
  (loop [next-beat (+ started (* 1000 heartbeat-seconds))]
    (let [now (System/currentTimeMillis)
          wait-ms (max 1 (min (- next-beat now) (- deadline now)))]
      (cond
        (.waitFor proc wait-ms TimeUnit/MILLISECONDS) (.exitValue proc)
        (>= (System/currentTimeMillis) deadline) :timeout
        :else (do (heartbeat step file started)
                  (recur (+ next-beat (* 1000 heartbeat-seconds))))))))

(defn- start [cmd file env]
  (let [pb (ProcessBuilder. ^java.util.List (mapv str cmd))]
    (.putAll (.environment pb) env)
    (.redirectErrorStream pb true)
    (.redirectOutput pb (fs/file file))
    (doto (.start pb)
      (-> .getOutputStream .close))))

(defn- report-timeout [step file started proc]
  (let [task (current-task file)]
    (kill-tree proc)
    (say "timed out after " (format-duration (- (System/currentTimeMillis) started))
         " in " (:name step) (when task (str " (at " task ")")))
    (say "command: " (str/join " " (:cmd step)))
    (run! say (tail-lines file 20))
    (say "Full log: " file)
    (say "Raise the limit with TIMEOUT_MINUTES=<minutes> (default " default-timeout-minutes ").")
    124))

(defn- report-failure [step file exit]
  (run! say (failure-output step file))
  (say "Full log: " file)
  exit)

(defn run-step
  "Runs one step quietly. Returns the exit code, or 124 on timeout."
  [step {:keys [index total deadline]}]
  (fs/create-dirs log-dir)
  (let [file (str (fs/path log-dir (str (:log step) ".log")))
        started (System/currentTimeMillis)
        _ (say (prefix index total) "Running " (:name step) " (log: " file ")")
        proc (start (:cmd step) file (:env step {}))
        hook (Thread. #(when (.isAlive proc) (kill-tree proc)))
        _ (.addShutdownHook (Runtime/getRuntime) hook)
        result (wait-for proc step file started deadline)
        elapsed (format-duration (- (System/currentTimeMillis) started))]
    (.removeShutdownHook (Runtime/getRuntime) hook)
    (cond
      (= result :timeout) (report-timeout step file started proc)
      (zero? result) (do (say (prefix index total) "Finished " (:name step) " in " elapsed) 0)
      :else (do (say (prefix index total) "Failed " (:name step) " after " elapsed " (exit " result ")")
                (report-failure step file result)))))

(defn run-steps
  "Runs steps in order, stopping at the first failure, and exits the process."
  [task-name steps]
  (let [total (count steps)
        started (System/currentTimeMillis)
        deadline (deadline)
        exit (reduce (fn [_ [i step]]
                       (let [code (run-step step {:index (inc i) :total total :deadline deadline})]
                         (if (zero? code) 0 (reduced code))))
                     0
                     (map-indexed vector steps))
        elapsed (format-duration (- (System/currentTimeMillis) started))]
    (if (zero? exit)
      (say task-name " succeeded in " elapsed)
      (say task-name " failed after " elapsed))
    (System/exit exit)))
