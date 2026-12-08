"""Check the independent CodeQL report, not just its finding count."""


def summarize(sarif, *, codeql, compiler):
    errors = []
    versions, compilers = set(), set()
    findings = warnings = 0

    def mapping(value, label):
        if not isinstance(value, dict):
            errors.append(f'Invalid {label} object')
            return {}
        return value

    def records(obj, key, *, required=False, nonempty=False):
        values = obj.get(key, None if required else [])
        if not isinstance(values, list) or (nonempty and not values):
            errors.append(f'Missing or invalid SARIF {key}')
            return []
        return [mapping(value, key) for value in values]

    sarif = mapping(sarif, 'report')
    if sarif.get('version') != '2.1.0':
        errors.append('Unexpected SARIF version')
    for run in records(sarif, 'runs', required=True, nonempty=True):
        tool = mapping(run.get('tool'), 'tool')
        driver = mapping(tool.get('driver'), 'driver')
        version = driver.get('semanticVersion')
        if driver.get('name') != 'CodeQL' or version != codeql:
            errors.append('Unexpected CodeQL tool identity')
        if isinstance(version, str):
            versions.add(version)
        findings += len(records(run, 'results', required=True))
        for invocation in records(run, 'invocations', required=True, nonempty=True):
            if invocation.get('executionSuccessful') is not True:
                errors.append('SARIF invocation did not confirm successful execution')
            for key in ('toolExecutionNotifications', 'toolConfigurationNotifications'):
                for notification in records(invocation, key):
                    # Absent severity is not proof of a benign notification.
                    if notification.get('level') not in ('none', 'note'):
                        warnings += 1
        properties = mapping(run.get('properties'), 'properties')
        for metric in records(properties, 'metricResults', required=True):
            if metric.get('ruleId') == 'java/telemetry/extraction-information':
                message = mapping(metric.get('message'), 'metric message').get('text')
                prefix = 'Kotlin Compiler Version: '
                if isinstance(message, str) and message.startswith(prefix):
                    compilers.add(message[len(prefix):].strip())
    if versions != {codeql}:
        errors.append('Expected CodeQL version not established')
    if compilers != {compiler}:
        errors.append('Expected extracted Kotlin compiler not established')
    if findings or warnings:
        errors.append('Independent CodeQL findings or analysis warnings require review')
    return {
        'findings': findings,
        'warning_or_error_notifications': warnings,
        'observed_codeql_versions': sorted(versions),
        'observed_compilers': sorted(compilers),
        'validation_errors': errors,
    }
