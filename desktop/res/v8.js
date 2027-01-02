// Runs in Deno for V8.java: a script per line in, its result per line out
import { createInterface } from "node:readline";
import { createContext, runInContext } from "node:vm";

const context = createContext({});

for await (const line of createInterface({ input: process.stdin })) {
  let answer;
  try {
    const result = runInContext(JSON.parse(line), context);
    answer = typeof result === "string" ? { text: result } : {};
  } catch (e) {
    answer = { error: String(e) };
  }
  console.log(JSON.stringify(answer));
}
