import { ESLint } from "eslint"
import { describe, expect, it } from "vitest"

// The dangerouslySetInnerHTML ban in eslint.config.js is a security rule, so a test keeps it from
// disappearing quietly in a config change.
describe("eslint.config.js", () => {
  const eslint = new ESLint({ cwd: import.meta.dirname })

  async function lint(code: string) {
    const [result] = await eslint.lintText(code, {
      filePath: "src/example.tsx",
    })
    return result.messages
  }

  it("rejects dangerouslySetInnerHTML", async () => {
    const messages = await lint(
      'export const Example = () => <div dangerouslySetInnerHTML={{ __html: "x" }} />\n'
    )

    expect(messages).toEqual([
      expect.objectContaining({
        ruleId: "no-restricted-syntax",
        message: expect.stringContaining("dangerouslySetInnerHTML"),
      }),
    ])
  })

  it("accepts text rendered as children", async () => {
    const messages = await lint(
      'export const Example = () => <div>{"x"}</div>\n'
    )

    expect(messages).toEqual([])
  })
})
