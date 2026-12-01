import { z } from "zod"

// Zod compiles faster object parsers with `new Function` unless told not to. The production CSP rightly has no
// 'unsafe-eval', so even Zod's probe for it, which it catches, shows in the console as a CSP violation. The
// responses here are small, so the plain parser is enough.
//
// Zod reads this when a schema is created, which happens as the modules load, so main.tsx imports this module
// before anything else.
z.config({ jitless: true })
