import fs from 'node:fs';
import path from 'node:path';

/**
 * Lightweight, zero-dependency JSON Schema Draft 2020-12 validator executing the
 * repository `.schema.json` contracts directly with `$ref` resolution, `oneOf`,
 * `additionalProperties`, numeric bounds, patterns, and array constraints.
 */
export function createSchemaRegistry(schemaRootDir) {
  const docCache = new Map();

  function loadSchemaFile(absPath) {
    const normalized = path.resolve(absPath);
    if (docCache.has(normalized)) return docCache.get(normalized);
    if (!fs.existsSync(normalized)) {
      throw new Error(`Missing JSON schema file: ${normalized}`);
    }
    const parsed = JSON.parse(fs.readFileSync(normalized, 'utf8'));
    docCache.set(normalized, parsed);
    return parsed;
  }

  function resolvePointer(rootDoc, pointer) {
    if (!pointer || pointer === '#') return rootDoc;
    const raw = pointer.startsWith('#') ? pointer.slice(1) : pointer;
    if (!raw) return rootDoc;
    const tokens = raw
      .split('/')
      .filter((t, idx) => !(idx === 0 && t === ''))
      .map((t) => t.replace(/~1/g, '/').replace(/~0/g, '~'));

    let current = rootDoc;
    for (const token of tokens) {
      if (current == null || typeof current !== 'object' || !(token in current)) {
        throw new Error(`Unresolvable JSON pointer "#${raw}" at segment "${token}"`);
      }
      current = current[token];
    }
    return current;
  }

  function resolveRef(currentFile, currentRootDoc, ref) {
    const hashIndex = ref.indexOf('#');
    const filePart = hashIndex >= 0 ? ref.slice(0, hashIndex) : ref;
    const pointerPart = hashIndex >= 0 ? ref.slice(hashIndex) : '#';

    const targetFile = filePart
      ? path.resolve(path.dirname(currentFile), filePart)
      : currentFile;
    const targetRootDoc = filePart ? loadSchemaFile(targetFile) : currentRootDoc;
    const targetSchema = resolvePointer(targetRootDoc, pointerPart);

    return { targetFile, targetRootDoc, targetSchema };
  }

  function matchesType(value, expectedType) {
    switch (expectedType) {
      case 'null':
        return value === null;
      case 'boolean':
        return typeof value === 'boolean';
      case 'string':
        return typeof value === 'string';
      case 'number':
        return typeof value === 'number' && Number.isFinite(value);
      case 'integer':
        return typeof value === 'number' && Number.isInteger(value);
      case 'array':
        return Array.isArray(value);
      case 'object':
        return value !== null && typeof value === 'object' && !Array.isArray(value);
      default:
        return false;
    }
  }

  function validateNode(value, schema, currentFile, rootDoc, dataPath, outErrors) {
    if (schema === true) return;
    if (schema === false) {
      outErrors.push(`${dataPath}: value is disallowed by schema`);
      return;
    }

    if (typeof schema.$ref === 'string') {
      const resolved = resolveRef(currentFile, rootDoc, schema.$ref);
      validateNode(
        value,
        resolved.targetSchema,
        resolved.targetFile,
        resolved.targetRootDoc,
        dataPath,
        outErrors
      );
      // In Draft 2020-12, sibling keywords next to $ref also apply if present.
    }

    if (schema.type !== undefined) {
      const allowedTypes = Array.isArray(schema.type) ? schema.type : [schema.type];
      if (!allowedTypes.some((t) => matchesType(value, t))) {
        outErrors.push(`${dataPath}: expected type ${allowedTypes.join('|')}, got ${Array.isArray(value) ? 'array' : value === null ? 'null' : typeof value}`);
        return;
      }
    }

    if (schema.const !== undefined && JSON.stringify(value) !== JSON.stringify(schema.const)) {
      outErrors.push(`${dataPath}: expected const ${JSON.stringify(schema.const)}, got ${JSON.stringify(value)}`);
    }

    if (Array.isArray(schema.enum)) {
      const hit = schema.enum.some((opt) => JSON.stringify(opt) === JSON.stringify(value));
      if (!hit) {
        outErrors.push(`${dataPath}: value ${JSON.stringify(value)} is not in enum [${schema.enum.join(', ')}]`);
      }
    }

    if (typeof value === 'string') {
      if (Number.isInteger(schema.minLength) && value.length < schema.minLength) {
        outErrors.push(`${dataPath}: string length ${value.length} < minLength ${schema.minLength}`);
      }
      if (Number.isInteger(schema.maxLength) && value.length > schema.maxLength) {
        outErrors.push(`${dataPath}: string length ${value.length} > maxLength ${schema.maxLength}`);
      }
      if (typeof schema.pattern === 'string') {
        const re = new RegExp(schema.pattern);
        if (!re.test(value)) {
          outErrors.push(`${dataPath}: string "${value}" does not match pattern /${schema.pattern}/`);
        }
      }
    }

    if (typeof value === 'number' && Number.isFinite(value)) {
      if (typeof schema.minimum === 'number' && value < schema.minimum) {
        outErrors.push(`${dataPath}: ${value} < minimum ${schema.minimum}`);
      }
      if (typeof schema.maximum === 'number' && value > schema.maximum) {
        outErrors.push(`${dataPath}: ${value} > maximum ${schema.maximum}`);
      }
    }

    if (Array.isArray(value)) {
      if (Number.isInteger(schema.minItems) && value.length < schema.minItems) {
        outErrors.push(`${dataPath}: array length ${value.length} < minItems ${schema.minItems}`);
      }
      if (Number.isInteger(schema.maxItems) && value.length > schema.maxItems) {
        outErrors.push(`${dataPath}: array length ${value.length} > maxItems ${schema.maxItems}`);
      }
      if (schema.items) {
        for (let i = 0; i < value.length; i++) {
          validateNode(value[i], schema.items, currentFile, rootDoc, `${dataPath}[${i}]`, outErrors);
        }
      }
    }

    if (value !== null && typeof value === 'object' && !Array.isArray(value)) {
      if (Array.isArray(schema.required)) {
        for (const reqKey of schema.required) {
          if (!(reqKey in value) || value[reqKey] === undefined) {
            outErrors.push(`${dataPath}: missing required property "${reqKey}"`);
          }
        }
      }

      const props = schema.properties ?? {};
      for (const [k, propSchema] of Object.entries(props)) {
        if (k in value && value[k] !== undefined) {
          validateNode(value[k], propSchema, currentFile, rootDoc, `${dataPath}.${k}`, outErrors);
        }
      }

      if (schema.additionalProperties !== undefined) {
        for (const [k, propVal] of Object.entries(value)) {
          if (k in props) continue;
          if (schema.additionalProperties === false) {
            outErrors.push(`${dataPath}: unexpected additional property "${k}"`);
          } else if (typeof schema.additionalProperties === 'object') {
            validateNode(
              propVal,
              schema.additionalProperties,
              currentFile,
              rootDoc,
              `${dataPath}.${k}`,
              outErrors
            );
          }
        }
      }
    }

    if (Array.isArray(schema.oneOf)) {
      let matchCount = 0;
      const branchErrors = [];
      for (let i = 0; i < schema.oneOf.length; i++) {
        const subErrors = [];
        validateNode(value, schema.oneOf[i], currentFile, rootDoc, dataPath, subErrors);
        if (subErrors.length === 0) {
          matchCount++;
        } else {
          branchErrors.push(`[branch ${i}: ${subErrors[0]}]`);
        }
      }
      if (matchCount !== 1) {
        outErrors.push(
          `${dataPath}: expected exactly 1 oneOf schema match, matched ${matchCount} (${branchErrors.slice(0, 3).join('; ')})`
        );
      }
    }

    if (Array.isArray(schema.anyOf)) {
      const anyMatched = schema.anyOf.some((sub) => {
        const subErrors = [];
        validateNode(value, sub, currentFile, rootDoc, dataPath, subErrors);
        return subErrors.length === 0;
      });
      if (!anyMatched) {
        outErrors.push(`${dataPath}: value matched none of anyOf branches`);
      }
    }

    if (Array.isArray(schema.allOf)) {
      for (const sub of schema.allOf) {
        validateNode(value, sub, currentFile, rootDoc, dataPath, outErrors);
      }
    }
  }

  return {
    validateFileAgainstSchema(data, relSchemaPath, label = relSchemaPath) {
      const absSchemaPath = path.resolve(schemaRootDir, relSchemaPath);
      const rootSchema = loadSchemaFile(absSchemaPath);
      const errors = [];
      validateNode(data, rootSchema, absSchemaPath, rootSchema, label, errors);
      return errors;
    },
  };
}
