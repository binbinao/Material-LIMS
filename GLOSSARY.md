# Material LIMS

A laboratory information management system that carries testing requests from intake through sampling, analysis, reporting and approval.

## Language

**Request (委托单)**:
A unit of testing work commissioned by a requester and carried through a defined lifecycle to completion or rejection.
_Avoid_: Commission, order, task

**Report (报告)**:
The result document produced for a Request; it is authored, reviewed and approved before the Request can complete.
_Avoid_: Result, document

**Sample (样品)**:
The physical specimen received and tracked for a Request.
_Avoid_: Specimen, material

**Lifecycle transition (生命周期流转)**:
A named, legal step that moves a Request or Report from one status to the next; every transition is authorized and recorded.
_Avoid_: Status change, state update

**Four-eyes (四眼原则)**:
The rule that a Report must be approved by someone other than its author.
_Avoid_: Reviewer check

**E-signature (电子签名)**:
The recorded identity, meaning and time attached when a Report is approved.
_Avoid_: Signature field, approval stamp

**Audit trail (审计轨迹)**:
The immutable record of who performed an action on a Request or Report and what changed.
_Avoid_: Log, history

**Data permission (数据权限)**:
The rule that limits which Requests, Samples, tasks and Reports a user may see, based on who they are.
_Avoid_: Row filter, access control

**Report capability (报告可执行动作)**:
The set of actions a given user may take on a given Report, with reasons when an action is unavailable.
_Avoid_: Button state, permission flag

**Publication (报告发布)**:
Making a Report available for editing outside LIMS and bringing edited content back into the Report.
_Avoid_: Upload, external edit
