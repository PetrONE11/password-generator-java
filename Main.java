package course.passwords;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.security.ProviderException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        PrintStream out = System.out;
        PrintStream err = System.err;
        String encoding = System.getProperty("sun.stdout.encoding");
        if (System.console() == null || "cp65001".equalsIgnoreCase(encoding)) {
            out = new PrintStream(out, true, StandardCharsets.UTF_8);
            err = new PrintStream(err, true, StandardCharsets.UTF_8);
        }
        int status = run(args, out, err);
        if (status != 0) {
            System.exit(status);
        }
    }

    private static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            String command = args.length == 0 ? "menu" : args[0];
            switch (command) {
                case "menu":
                    if (args.length > 1) {
                        throw new IllegalArgumentException("Для меню параметры не нужны.");
                    }
                    menu(out);
                    break;
                case "generate":
                    requireCount(args, 6);
                    PasswordPolicy policy = parsePolicy(args);
                    out.println(new PasswordGenerator().generate(policy));
                    break;
                case "benchmark":
                    requireCount(args, 1);
                    new PasswordBenchmark(new PasswordGenerator()).run(out);
                    break;
                default:
                    throw new IllegalArgumentException("Неизвестная команда: " + command + ".");
            }
            if (out.checkError()) {
                err.println("Ошибка записи в стандартный поток вывода.");
                return 1;
            }
            return 0;
        } catch (IllegalArgumentException error) {
            err.println("Ошибка: " + error.getMessage());
            return 2;
        } catch (ProviderException error) {
            err.println("Не удалось получить случайные данные от поставщика Java.");
            return 1;
        }
    }

    private static void menu(PrintStream out) {
        Scanner input = new Scanner(System.in, StandardCharsets.UTF_8);
        PasswordGenerator generator = new PasswordGenerator();
        try {
            while (true) {
                out.println("1. Рассчитать время создания паролей разной длины и сложности");
                out.println("   (от 10 000 до 1 000 000 символов)");
                out.println("2. Создать пароль");
                out.println("3. Выход");
                int choice = number(input, out, "Ваш выбор", 1, 3);
                if (choice == 3) {
                    return;
                }
                if (choice == 1) {
                    new PasswordBenchmark(generator).run(out, true);
                } else {
                    createPassword(input, out, generator);
                }
                out.println();
            }
        } catch (NoSuchElementException end) {
            out.println();
        }
    }

    private static void createPassword(Scanner input, PrintStream out, PasswordGenerator generator) {
        PasswordPolicy policy = settings(input, out);
        while (true) {
            out.println();
            out.println("Ваш пароль:");
            out.println(generator.generate(policy));
            out.println();
            out.println("1 - ещё пароль с теми же настройками");
            out.println("2 - изменить настройки");
            out.println("0 - вернуться в главное меню");
            int action = number(input, out, "Ваш выбор", 0, 2);
            if (action == 0) {
                return;
            }
            if (action == 2) {
                policy = settings(input, out);
            }
        }
    }

    private static PasswordPolicy settings(Scanner input, PrintStream out) {
        out.println();
        int length = number(input, out, "Длина пароля", 1, PasswordPolicy.MAX_LENGTH);
        out.println("Язык: 1 - английский, 2 - русский, 3 - оба");
        String[] languages = {"en", "ru", "en,ru"};
        String language = languages[number(input, out, "Язык", 1, 3) - 1];
        out.println("Регистр: 1 - строчные, 2 - ПРОПИСНЫЕ, 3 - оба");
        String[] cases = {"lower", "upper", "both"};
        String letterCase = cases[number(input, out, "Регистр", 1, 3) - 1];
        out.println("Добавить спецсимволы? 1 - да, 2 - нет");
        boolean symbols = number(input, out, "Ваш выбор", 1, 2) == 1;
        String digits = readDigits(input, out);
        while (true) {
            try {
                return PasswordPolicy.of(length, language, letterCase, symbols, digits);
            } catch (IllegalArgumentException error) {
                out.println(error.getMessage());
                length = number(input, out, "Новая длина", 1, PasswordPolicy.MAX_LENGTH);
            }
        }
    }

    private static int number(Scanner input, PrintStream out, String label, int min, int max) {
        while (true) {
            out.print(label + " (" + min + "-" + max + "): ");
            out.flush();
            try {
                int value = Integer.parseInt(input.nextLine().trim());
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException error) {
                // Неверный ввод можно исправить, сохранив предыдущие ответы.
            }
            out.println("Введите целое число от " + min + " до " + max + ".");
        }
    }

    private static String readDigits(Scanner input, PrintStream out) {
        out.println("Каждая указанная цифра войдёт в пароль. Других цифр не будет.");
        while (true) {
            out.print("Цифры без повторов (например 02468) или Enter без цифр: ");
            out.flush();
            String digits = input.nextLine().trim().replace(" ", "").replace(",", "");
            if (digits.isEmpty()) {
                return "-";
            }
            try {
                PasswordPolicy.checkDigits(digits);
                return digits;
            } catch (IllegalArgumentException error) {
                out.println(error.getMessage());
            }
        }
    }

    private static void requireCount(String[] args, int count) {
        if (args.length != count) {
            throw new IllegalArgumentException("Неверное число аргументов команды.");
        }
    }

    private static PasswordPolicy parsePolicy(String[] args) {
        int length;
        try {
            length = Integer.parseInt(args[1]);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("Длина должна быть целым числом.", error);
        }
        boolean withSymbols;
        switch (args[4]) {
            case "yes":
                withSymbols = true;
                break;
            case "no":
                withSymbols = false;
                break;
            default:
                throw new IllegalArgumentException("Спецсимволы: yes или no.");
        }
        return PasswordPolicy.of(length, args[2], args[3], withSymbols, args[5]);
    }

}

final class PasswordPolicy {
    static final int MAX_LENGTH = 1_000_000;
    private static final String EN_LOWER = "abcdefghijklmnopqrstuvwxyz";
    private static final String EN_UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String RU_LOWER = "абвгдеёжзийклмнопрстуфхцчшщъыьэюя";
    private static final String RU_UPPER = "АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ";
    private static final String SYMBOLS = "!@#$%^&*()-_=+[]{}:,.?";

    private final int length;
    private final List<String> requiredGroups;
    private final String alphabet;

    private PasswordPolicy(int length, List<String> groups) {
        if (length < 1 || length > MAX_LENGTH) {
            throw new IllegalArgumentException("Длина должна быть от 1 до 1 000 000.");
        }
        if (length < groups.size()) {
            throw new IllegalArgumentException(
                    "Для этих условий минимальная длина: " + groups.size() + ".");
        }
        this.length = length;
        this.requiredGroups = List.copyOf(groups);
        this.alphabet = String.join("", groups);
    }

    static PasswordPolicy of(int length, String languages, String letterCase,
                             boolean withSymbols, String digits) {
        List<String> groups = new ArrayList<>();
        boolean lower = letterCase.equals("lower") || letterCase.equals("both");
        boolean upper = letterCase.equals("upper") || letterCase.equals("both");
        if (!lower && !upper) {
            throw new IllegalArgumentException("Регистр: lower, upper или both.");
        }
        switch (languages) {
            case "en":
                addLanguage(groups, lower, upper, EN_LOWER, EN_UPPER);
                break;
            case "ru":
                addLanguage(groups, lower, upper, RU_LOWER, RU_UPPER);
                break;
            case "en,ru":
            case "ru,en":
                addLanguage(groups, lower, upper, EN_LOWER, EN_UPPER);
                addLanguage(groups, lower, upper, RU_LOWER, RU_UPPER);
                break;
            default:
                throw new IllegalArgumentException("Языки: en, ru или en,ru.");
        }
        if (withSymbols) {
            groups.add(SYMBOLS);
        }
        addDigits(groups, digits);
        return new PasswordPolicy(length, groups);
    }

    private static void addLanguage(List<String> groups, boolean lower, boolean upper,
                                    String lowercase, String uppercase) {
        if (lower) {
            groups.add(lowercase);
        }
        if (upper) {
            groups.add(uppercase);
        }
    }

    private static void addDigits(List<String> groups, String digits) {
        checkDigits(digits);
        if (!digits.equals("-")) {
            for (char digit : digits.toCharArray()) {
                groups.add(String.valueOf(digit));
            }
        }
    }

    static void checkDigits(String digits) {
        if (digits.equals("-")) {
            return;
        }
        if (digits.isEmpty() || digits.length() > 10) {
            throw new IllegalArgumentException("Введите от 1 до 10 разных цифр или -.");
        }
        boolean[] used = new boolean[10];
        for (int i = 0; i < digits.length(); i++) {
            char digit = digits.charAt(i);
            if (digit < '0' || digit > '9') {
                throw new IllegalArgumentException("Разрешены только цифры от 0 до 9.");
            }
            int index = digit - '0';
            if (used[index]) {
                throw new IllegalArgumentException("Цифры должны быть без повторений.");
            }
            used[index] = true;
        }
    }

    int length() {
        return length;
    }

    List<String> requiredGroups() {
        return requiredGroups;
    }

    String alphabet() {
        return alphabet;
    }
}

final class PasswordGenerator {
    private final SecureRandom random = new SecureRandom();

    String generate(PasswordPolicy policy) {
        char[] password = new char[policy.length()];
        int index = 0;
        for (String group : policy.requiredGroups()) {
            password[index++] = pick(group);
        }
        while (index < password.length) {
            password[index++] = pick(policy.alphabet());
        }
        shuffle(password);
        return new String(password);
    }

    String randomAlgorithm() {
        return random.getAlgorithm() + "/" + random.getProvider().getName();
    }

    private char pick(String group) {
        return group.charAt(random.nextInt(group.length()));
    }

    private void shuffle(char[] password) {
        for (int i = password.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char current = password[i];
            password[i] = password[j];
            password[j] = current;
        }
    }
}

final class PasswordBenchmark {
    private static final int[] LENGTHS = {10_000, 50_000, 100_000, 250_000, 500_000, 1_000_000};
    private static final int WARMUPS = 3;
    private static final int SAMPLES = 7;
    private static volatile int checksum;

    private final PasswordGenerator generator;

    PasswordBenchmark(PasswordGenerator generator) {
        this.generator = generator;
    }

    void run(PrintStream out) {
        run(out, false);
    }

    void run(PrintStream out, boolean interactive) {
        if (interactive) {
            out.println();
            out.println("A - строчные английские буквы");
            out.println("B - английские буквы обоих регистров и все цифры");
            out.println("C - английские и русские буквы обоих регистров, спецсимволы и цифры 02468");
            out.printf("Для каждой строки выполняются %d прогрева и %d замеров.%n", WARMUPS, SAMPLES);
            out.println("Результаты появятся по мере готовности. Дождитесь возврата в меню.");
            out.printf("%9s %8s %12s %13s %12s%n",
                    "Длина", "Профиль", "Мин., мс", "Медиана, мс", "Макс., мс");
        } else {
            out.println("# Java: " + System.getProperty("java.runtime.version"));
            out.println("# OS: " + System.getProperty("os.name") + " " + System.getProperty("os.arch"));
            out.println("# RNG: " + generator.randomAlgorithm());
            out.printf("# warmups_per_case=%d; samples_per_case=%d%n", WARMUPS, SAMPLES);
            out.println("profile,length,alphabet,groups,min_ms,median_ms,max_ms");
        }
        for (int length : LENGTHS) {
            measure(out, interactive, "A", PasswordPolicy.of(length, "en", "lower", false, "-"));
            measure(out, interactive, "B", PasswordPolicy.of(length, "en", "both", false, "0123456789"));
            measure(out, interactive, "C", PasswordPolicy.of(length, "en,ru", "both", true, "02468"));
        }
    }

    private void measure(PrintStream out, boolean interactive, String profile, PasswordPolicy policy) {
        for (int i = 0; i < WARMUPS; i++) {
            consume(generator.generate(policy));
        }
        long[] nanos = new long[SAMPLES];
        for (int i = 0; i < nanos.length; i++) {
            long start = System.nanoTime();
            String password = generator.generate(policy);
            nanos[i] = System.nanoTime() - start;
            consume(password);
        }
        Arrays.sort(nanos);
        double min = millis(nanos[0]);
        double median = millis(nanos[nanos.length / 2]);
        double max = millis(nanos[nanos.length - 1]);
        if (interactive) {
            out.printf("%9d %8s %12.3f %13.3f %12.3f%n", policy.length(), profile, min, median, max);
        } else {
            out.printf(Locale.ROOT, "%s,%d,%d,%d,%.3f,%.3f,%.3f%n", profile, policy.length(),
                    policy.alphabet().length(), policy.requiredGroups().size(), min, median, max);
        }
    }

    private static void consume(String password) {
        checksum = password.length() ^ password.charAt(0) ^ password.charAt(password.length() - 1);
    }

    private static double millis(long nanos) {
        return nanos / 1_000_000.0;
    }
}
