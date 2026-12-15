(ns devtasks
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [runner]))

(def gradlew
  (str (fs/absolutize (if (fs/windows?) "gradlew.bat" "gradlew"))))

(defn- gradle [log name & args]
  {:name name
   :log log
   :summary :gradle
   :cmd (into [gradlew "--console=plain"] args)})

(defn- bb-script [log name & args]
  {:name name
   :log log
   :cmd (into ["bb"] args)})

(def steps
  {:format (gradle "format" "ktlint format" "ktlintFormat")
   :format-check (gradle "format-check" "ktlint check" "-PktlintFailOnError=true" "ktlintCheck")
   :class-size (bb-script "class-size" "class size check" "-f" ".github/check-class-size-mine.clj")
   :release-tests (bb-script "release-tests" "release tooling tests" "--classpath" ".github" ".github/release_test.clj")
   :changelog-tests (bb-script "changelog-tests" "changelog migration tests" "--classpath" ".github" ".github/migrate_changelog_test.clj")
   :test (gradle "test" "gradle test" "test")
   :test-plugin (gradle "test" "gradle test (plugin module)" ":test")
   :build (gradle "build" "gradle buildPlugin" "buildPlugin")
   :benchmarks (gradle "benchmarks" "gradle benchmarks" ":benchmarks:jmh")})

(defn- java-executable []
  (if-let [home (not-empty (System/getenv "JAVA_HOME"))]
    (str (fs/path home "bin" (if (fs/windows?) "java.exe" "java")))
    "java"))

(defn- java-major-version [java]
  (let [{:keys [exit err out]} (p/sh {:continue true} java "-version")
        text (str err out)]
    (when (zero? exit)
      (some-> (re-find #"version \"(\d+)(?:\.(\d+))?" text)
              (as-> [_ major minor] (if (= major "1") minor major))
              parse-long))))

(def ^:private min-gradle-jdk 17)
(def ^:private max-gradle-jdk 25)

(defn- supported-gradle-jdk? [version]
  (and version (<= min-gradle-jdk version max-gradle-jdk)))

(defn- jdk-suggestion []
  (when-let [home (not-empty (System/getenv "JAVA_HOME"))]
    (some->> (fs/parent home)
             fs/list-dir
             (filter #(when-let [[_ major] (re-find #"(?:^|\D)(\d{2})(?:\D|$)" (str (fs/file-name %)))]
                        (supported-gradle-jdk? (parse-long major))))
             (filter #(fs/exists? (fs/path % "bin")))
             first
             str)))

(defn- ensure-gradle-jdk! []
  (let [java (java-executable)
        version (try (java-major-version java) (catch Exception _ nil))]
    (when-not (supported-gradle-jdk? version)
      (println (str "Gradle needs JDK " min-gradle-jdk "-" max-gradle-jdk ", but " java " is "
                    (if version (str "JDK " version) "not runnable") "."))
      (println (str "Set JAVA_HOME to a JDK " min-gradle-jdk "-" max-gradle-jdk " install, then re-run."))
      (when-let [jdk (jdk-suggestion)]
        (println (str "For example: export JAVA_HOME=\"" jdk "\"")))
      (System/exit 1))))

(defn- run [task-name step-keys]
  (let [selected (mapv steps step-keys)]
    (when (some #(= :gradle (:summary %)) selected)
      (ensure-gradle-jdk!))
    (runner/run-steps task-name selected)))

(defn kill-ide []
  (if (fs/windows?)
    (p/sh {:continue true} "powershell" "-NoProfile" "-ExecutionPolicy" "Bypass" "-File" ".github/kill-ide.ps1")
    (p/sh {:continue true} "bash" ".github/kill-ide.sh")))

(defn- git-lines [& args]
  (let [{:keys [exit out]} (apply p/sh {:continue true} "git" args)]
    (if (zero? exit) (remove str/blank? (str/split-lines out)) [])))

(defn changed-files []
  (->> (concat (git-lines "diff" "--name-only" "HEAD")
               (git-lines "diff" "--name-only" "master...HEAD")
               (git-lines "ls-files" "--others" "--exclude-standard"))
       (map #(str/replace % "\\" "/"))
       distinct))

(def ^:private gradle-build-files
  #{"build.gradle.kts" "settings.gradle.kts" "gradle.properties" "gradlew" "gradlew.bat"})

(defn- kotlin-file? [path]
  (boolean (re-find #"\.kts?$" path)))

(defn- shared-build-file? [path]
  (or (contains? gradle-build-files path)
      (str/starts-with? path "gradle/")))

(defn- plugin-module-file? [path]
  (str/starts-with? path "src/"))

(defn- affects-gradle? [path]
  (or (shared-build-file? path)
      (plugin-module-file? path)
      (str/starts-with? path "core/")
      (str/starts-with? path "benchmarks/")))

(defn- release-tooling-file? [path]
  (and (str/starts-with? path ".github/")
       (str/ends-with? path ".clj")))

(defn iter-steps [files]
  (let [gradle-files (filter affects-gradle? files)
        plugin-only? (every? plugin-module-file? gradle-files)]
    (cond-> []
      (some kotlin-file? files) (into [:format :format-check :class-size])
      (some release-tooling-file? files) (into [:release-tests :changelog-tests])
      (and (seq gradle-files) plugin-only?) (conj :test-plugin)
      (and (seq gradle-files) (not plugin-only?)) (conj :test))))

(def all-iter-steps
  [:format :format-check :class-size :release-tests :changelog-tests :test])

(defn iter [& args]
  (let [all? (or (some #{"--all"} args) (= "1" (System/getenv "ALL")))
        step-keys (if all? all-iter-steps (iter-steps (changed-files)))]
    (if (empty? step-keys)
      (println "iter: no changes that need checking. Use `make iter-all` to run every check.")
      (do (when (some #{:test :test-plugin} step-keys) (kill-ide))
          (run "iter" step-keys)))))

(defn test-all []
  (kill-ide)
  (run "test" [:test]))

(defn build [] (run "build" [:build]))

(defn format-code [] (run "format" [:format]))

(defn format-check [] (run "format-check" [:format-check]))

(defn class-size [] (run "class-size" [:class-size]))

(defn test-release-script [] (run "test-release-script" [:release-tests :changelog-tests]))

(defn benchmarks [] (run "benchmarks" [:benchmarks]))

(defn- idea-logs []
  (fs/glob "build/idea-sandbox" "*/log/idea.log"))

(defn- run-interactive [& args]
  (ensure-gradle-jdk!)
  (System/exit (:exit (apply p/shell {:continue true} gradlew args))))

(defn run-ide []
  (run! fs/delete-if-exists (idea-logs))
  (run-interactive "runIde"))

(def default-rider-home "C:/Program Files/JetBrains/JetBrains Rider 2026.1.1")

(defn run-rider []
  (run! fs/delete-if-exists (idea-logs))
  (run-interactive "runRiderIde"
                   (str "-PriderHome=" (or (not-empty (System/getenv "RIDER_HOME")) default-rider-home))))

(defn- print-new-lines [file offset]
  (let [size (fs/size file)]
    (if (<= size offset)
      size
      (with-open [raf (java.io.RandomAccessFile. (str file) "r")]
        (let [buf (byte-array (- size offset))]
          (.seek raf offset)
          (.readFully raf buf)
          (doseq [line (str/split-lines (String. buf))
                  :when (str/includes? line "codescene.jetbrains")]
            (println line))
          (flush)
          size)))))

(defn logs []
  (let [file (first (idea-logs))]
    (when-not file
      (println "No idea.log found under build/idea-sandbox. Start the IDE with `make run-ide` first.")
      (System/exit 1))
    (loop [offset 0]
      (let [next-offset (print-new-lines file offset)]
        (Thread/sleep 500)
        (recur next-offset)))))

(defn rm-nul []
  (when (fs/windows?)
    (p/sh {:continue true} "powershell" "-NoProfile" "-ExecutionPolicy" "Bypass" "-File" ".github/rm-nul.ps1")))
